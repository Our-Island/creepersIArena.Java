package top.ourisland.creepersiarena.core.bootstrap

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import org.bukkit.plugin.java.JavaPlugin
import top.ourisland.creepersiarena.api.database.IDatabaseMigrationRegistry
import top.ourisland.creepersiarena.api.database.IDatabaseService
import top.ourisland.creepersiarena.core.bootstrap.HostLifecycle.State
import top.ourisland.creepersiarena.core.command.CiaCommandRegistrar
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.CommandBindings
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.database.*
import top.ourisland.creepersiarena.core.extension.discovery.ComponentCatalog
import top.ourisland.creepersiarena.core.extension.loading.BundledExtensionExtractor
import top.ourisland.creepersiarena.core.extension.loading.PaperExtensions
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.player.SessionRoster
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.game.api.player.ReadyRequests
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge
import top.ourisland.creepersiarena.paper.adapter.PaperScheduler
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.Task
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.*
import kotlinx.coroutines.future.await
import kotlinx.coroutines.future.future

internal class PluginBootstrap {

    @Volatile
    private var host: Host? = null

    fun enable(plugin: JavaPlugin, scheduler: PaperScheduler) {
        check(host?.terminated != false) { "Plugin already started" }
        val current = Host(plugin, scheduler)
        host = current
        try {
            current.start()
        } catch (failure: Throwable) {
            try {
                current.close()
            } catch (cleanup: Throwable) {
                if (failure !== cleanup) failure.addSuppressed(cleanup)
            }
            throw failure
        }
    }

    fun reload(): CompletionStage<Unit> =
        host?.reload() ?: CompletableFuture.failedFuture(IllegalStateException("Plugin disabled"))

    fun disable() {
        host?.close()
    }

    private class Host(
        private val plugin: JavaPlugin,
        private val scheduler: PaperScheduler,
    ) {

        private val log = plugin.slF4JLogger
        private val scope = CoroutineScope(
            SupervisorJob() + CoroutineName(plugin.name) + Dispatchers.Default +
                    CoroutineExceptionHandler { _, failure ->
                        log.error("[Bootstrap] Unhandled failure", failure)
                    }
        )
        private val lifecycle = HostLifecycle()
        val terminated get() = lifecycle.terminated
        private val producers = mutableListOf<Task>()
        private var database: JdbcDatabaseService? = null
        private var runtime: ExtensionRuntime? = null
        private var features: Features? = null
        private var commands: CommandBindings? = null
        private var startup: Job? = null
        private val state get() = lifecycle.state
        private val ready get() = lifecycle.ready

        @OptIn(ExperimentalCoroutinesApi::class)
        fun start() {
            PaperEventBridge.register(plugin, scheduler)
            plugin.server.onlinePlayers.forEach { scheduler.bind(it) }
            val access = CommandAccess(::ready) { checkNotNull(commands) }
            plugin.lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) {
                CiaCommandRegistrar.register(access, it.registrar())
            }

            val config = ConfigManager(plugin, log)
            config.loadCore()
            val storage = config.globalConfig.database
            val db = JdbcDatabaseService(plugin, log, storage)
            database = db
            val namespaces = NamespaceRegistry()
            val migrations = DatabaseMigrationRegistry().apply {
                registerMigration(namespaces.coreOwner(), CoreSchemaMigration())
                registerMigration(namespaces.coreOwner(), CorePreferenceSchemaMigration())
            }
            val runner = DatabaseMigrationRunner(db, migrations, storage, log)
            runner.runAll()
            val coreVersions = migrations.migrations()
            val catalog = ComponentCatalog(namespaces)
            BundledExtensionExtractor(plugin, log).extractAll()
            val connections = PlayerLifecycleManager()
            lateinit var roster: SessionRoster
            val extensions = PaperExtensions(
                plugin, catalog, migrations,
                mapOf(
                    PaperTasks::class.java to scheduler,
                    IDatabaseService::class.java to db,
                    IDatabaseMigrationRegistry::class.java to migrations,
                ),
            ) {
                check(state == State.STARTING)
                config.reloadAll()
                check(storage == config.globalConfig.database) {
                    "Extension resources changed the database configuration during startup"
                }
                val installed = Features(
                    plugin, scheduler, scope, config, db, catalog,
                    checkNotNull(runtime), roster, namespaces, ::ready,
                )
                features = installed
                if (migrations.migrations() != coreVersions) runner.runAll()
                installed.publish()
            }
            val games = ExtensionRuntime(
                scope, plugin.pluginMeta.version, log,
                arenas = { mode -> installed().arenas.arenasOf(mode).map { it.id } },
                dataDirectory = config.dataDir.resolve("extension-data"),
                services = mapOf(
                    ReadyRequests::class.java to ReadyRequests { view, member ->
                        roster.toggle(view, member)
                    },
                ),
                namespaces = namespaces,
                connections = connections,
                playerEffects = { id, effect ->
                    installed().sessionPlayers.presentation.dispatch(id, effect)
                },
                hub = { installed().sessionPlayers.hub(it) },
                disabledModes = { config.globalConfig.game.disabledModes },
                host = extensions,
                fileContext = EmptyCoroutineContext,
            )
            runtime = games
            roster = SessionRoster(games, log, scope)
            val opening = scope.async(Dispatchers.Unconfined) {
                val descriptors = games.load(config.dataDir.resolve("extensions"))
                descriptors.forEach {
                    log.info("[Extension] Enabled {} v{}", it.id.value, it.version)
                }
                val mode = config.globalConfig.game.defaultMode ?: return@async
                require(mode in games.playerModes) { "Unavailable default mode: $mode" }
                games.coordinator.start(mode)
            }
            startup = opening
            if (opening.isCompleted) {
                opening.getCompletionExceptionOrNull()?.let { throw it }
                finishStart(extensions)
                return
            }
            opening.invokeOnCompletion { error ->
                if (state != State.STARTING) return@invokeOnCompletion
                scheduler.global(1) {
                    if (state != State.STARTING) return@global
                    try {
                        if (error != null) throw error
                        finishStart(extensions)
                    } catch (failure: Throwable) {
                        log.error("[Bootstrap] Startup failed", failure)
                        plugin.server.pluginManager.disablePlugin(plugin)
                    }
                }.completion().whenComplete { result, failure ->
                    if (state == State.STARTING && result != TaskResult.COMPLETED) {
                        log.error(
                            "[Bootstrap] Startup handoff failed: {}",
                            result,
                            failure ?: error
                        )
                        beginStop()
                    }
                }
            }
        }

        private fun installed() = checkNotNull(features) { "Content is not configured" }

        private fun finishStart(extensions: PaperExtensions) {
            lifecycle.publish {
                val app = installed()
                commands = app.commands(extensions, ::reload)
                extensions.registerListeners()
                app.bindListeners()
                app.start { producers += it }
                app.players.restore(plugin.server.onlinePlayers)
            }
            log.info("[Bootstrap] Enabled.")
        }

        fun reload(): CompletionStage<Unit> {
            val result = lifecycle.reload { scope.future { reloadRuntime() } }
            return result.whenComplete { _, failure ->
                if (failure != null && ready) log.error("[Bootstrap] Reload failed", failure)
            }.minimalCompletionStage()
        }

        private suspend fun reloadRuntime() {
            val app = installed()
            var restore = emptyList<() -> Unit>()
            checkNotNull(runtime).coordinator.reload(
                prepare = { active ->
                    var prepared: PlayerSettings? = null
                    onGlobal(State.READY) {
                        restore = app.checkpoints()
                        prepared = app.reload(active)
                    }
                    prepared
                },
                rollback = { failure ->
                    if (ready && restore.isNotEmpty()) {
                        onGlobal(State.READY) {
                            for (undo in restore.asReversed()) {
                                try {
                                    undo()
                                } catch (error: Throwable) {
                                    if (error !== failure) failure.addSuppressed(error)
                                }
                            }
                        }
                    }
                },
            ) { app.settings.resolve(it).players }
            onGlobal(State.READY) { app.players.restore(plugin.server.onlinePlayers) }
        }

        private suspend fun onGlobal(expected: State, action: () -> Unit) {
            scheduler.global(1) {
                check(state == expected) { "Plugin state changed during $expected" }
                action()
            }.use {
                val outcome = it.completion().await()
                check(outcome == TaskResult.COMPLETED) { "Global task ended with $outcome" }
            }
        }

        fun close() {
            beginStop()
            lifecycle.awaitStop()
        }

        private fun beginStop() = lifecycle.stop(::shutdown)

        private fun shutdown() {
            var primary: Throwable? = null
            fun failed(name: String, failure: Throwable) {
                log.error("[Bootstrap] Failed to stop {}", name, failure)
                val first = primary
                if (first == null) primary = failure
                else if (failure !== first) first.addSuppressed(failure)
            }

            fun release(name: String, action: () -> Unit) {
                try {
                    action()
                } catch (failure: Throwable) {
                    failed(name, failure)
                }
            }

            startup?.cancel()
            release("listeners") { PaperEventBridge.unregisterAll(plugin) }
            producers.asReversed().forEach { release("producer", it::close) }
            producers.clear()
            val drain = scope.async(Dispatchers.Unconfined) {
                try {
                    withTimeout(25_000) {
                        startup?.join()
                        runtime?.close { features?.stopMutations() }
                    }
                } catch (failure: Throwable) {
                    failed("session and extensions", failure)
                }
                features?.stop(::release)
                withContext(Dispatchers.IO) {
                    release("database") {
                        database?.shutdown { features?.data?.flushParticipants() }
                    }
                }
            }
            drain.invokeOnCompletion { error ->
                if (error != null) failed("shutdown", error)
                release("scheduler", scheduler::close)
                scope.cancel()
                lifecycle.finish(primary)
            }
        }

    }

}
