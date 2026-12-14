package top.ourisland.creepersiarena.core.bootstrap

import org.bukkit.plugin.java.JavaPlugin
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.bootstrap.discovery.AnnotationComponentScanner
import top.ourisland.creepersiarena.core.bootstrap.discovery.ComponentCatalog
import top.ourisland.creepersiarena.core.bootstrap.discovery.ModuleOrderResolver
import top.ourisland.creepersiarena.core.bootstrap.module.ConfigModule
import top.ourisland.creepersiarena.core.bootstrap.module.DatabaseModule
import top.ourisland.creepersiarena.core.bootstrap.module.MutationModule
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.database.DatabaseMigrationRegistry
import top.ourisland.creepersiarena.core.extension.loading.BundledExtensionExtractor
import top.ourisland.creepersiarena.core.extension.loading.PaperExtensions
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.core.game.death.DeathResolutionService
import top.ourisland.creepersiarena.core.game.lobby.LobbyManager
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.core.job.JobPreferences
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
import top.ourisland.creepersiarena.core.utils.I18n
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.game.api.player.ReadyRequests
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge
import top.ourisland.creepersiarena.paper.adapter.PaperScheduler
import top.ourisland.creepersiarena.paper.adapter.PlayerConnections
import top.ourisland.creepersiarena.paper.adapter.PlayerEvents
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.SessionSettings
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.measureTime
import kotlinx.coroutines.*
import kotlinx.coroutines.future.await
import kotlinx.coroutines.future.future

class PluginBootstrap {

    private var host: Host? = null

    fun enable(plugin: JavaPlugin, scheduler: PaperScheduler) {
        check(host == null) { "Plugin already started" }
        val runtime = BootstrapRuntime(plugin, ::reload)
        val current = Host(runtime, scheduler)
        host = current
        try {
            val elapsed = measureTime { current.start() }
            runtime.log.info("[Bootstrap] Enabled in {}ms.", elapsed.inWholeMilliseconds)
            runtime.log.info("creepersIArena is enabled!")
        } catch (failure: Throwable) {
            host = null
            current.close()
            throw failure
        }
    }

    fun reload(): CompletionStage<Unit> =
        host?.reload() ?: CompletableFuture.failedFuture(IllegalStateException("Plugin disabled"))

    fun disable() {
        val current = host ?: return
        host = null
        current.close()
    }

    private class Host(
        private val rt: BootstrapRuntime,
        private val scheduler: PaperScheduler,
    ) : AutoCloseable {

        private val plugin = rt.plugin
        private val log = rt.log
        private val scope = CoroutineScope(
            SupervisorJob() + CoroutineName(plugin.name) + Dispatchers.Default +
                    CoroutineExceptionHandler { context, failure ->
                        log.error(
                            "[Bootstrap] Unhandled failure in {}",
                            context[CoroutineName],
                            failure
                        )
                    }
        )
        private var reloadTask: CompletableFuture<Unit>? = null
        private lateinit var players: PlayerConnections
        private val installed = mutableListOf<IBootstrapModule>()

        fun start() {
            rt.putService(CoroutineScope::class.java, scope)
            rt.putService(PaperTasks::class.java, scheduler)
            PaperEventBridge.register(plugin, scheduler)
            plugin.server.onlinePlayers.forEach { scheduler.bind(it) }

            val config = ConfigManager(plugin, log)
            config.loadCore()
            rt.putService(ConfigManager::class.java, config)
            val storage = config.globalConfig.database
            val database = DatabaseModule()
            install(database)
            runStage(database, StagePhase.START)
            val migrations = rt.requireService(DatabaseMigrationRegistry::class.java)
            val coreVersions = migrations.migrations()

            val namespaces = NamespaceRegistry()
            rt.putService(NamespaceRegistry::class.java, namespaces)
            val catalog = ComponentCatalog(namespaces)
            AnnotationComponentScanner().scanInto(plugin, plugin.javaClass.packageName, catalog)
            rt.putService(ComponentCatalog::class.java, catalog)
            val extensions = PaperExtensions(rt, catalog) {
                val modules = ModuleOrderResolver().sort(catalog.modules())
                install(modules.single { it is ConfigModule })
                check(storage == config.globalConfig.database) {
                    "Extension resources changed the database configuration during startup"
                }
                modules.filterNot { it is ConfigModule || it is DatabaseModule }.forEach(::install)
                if (migrations.migrations() != coreVersions) runStage(database, StagePhase.START)
            }
            rt.putService(PaperExtensions::class.java, extensions)
            loadExtensions(namespaces, extensions, config)
            extensions.registerListeners()

            val binder = ListenerBinder(rt)
            val runtime = rt.requireService(ExtensionRuntime::class.java)
            val preferences = rt.requireService(JobPreferences::class.java)
            players =
                PlayerConnections(scope, scheduler, runtime.coordinator, log, preferences::load)
            binder.register("PlayerConnections") { players }
            binder.register("PlayerEvents") {
                PlayerEvents(
                    runtime.connections, runtime.sessions::active, log,
                    rt.requireService(DeathResolutionService::class.java),
                )
            }
            installed.forEach { it.registerListeners(binder) }
            log.info("[Bootstrap-Listener] Registered {} listeners", binder.registeredCount)
            installed.filterNot { it is DatabaseModule }.forEach { runStage(it, StagePhase.START) }
            val mode = config.globalConfig.game.defaultMode
            if (mode == null) {
                log.info("[Game] No default mode configured; skipping automatic game start.")
            } else {
                require(mode in runtime.playerModes) { "Unavailable default mode: $mode" }
                val start = scope.future(start = CoroutineStart.UNDISPATCHED) {
                    runtime.coordinator.start(mode)
                }
                checkNotNull(start.getNow(null)) {
                    start.cancel(false)
                    "Default mode startup suspended during plugin enable"
                }
            }
            rt.ready = true
            players.restore(plugin.server.onlinePlayers)
        }

        private fun loadExtensions(
            namespaces: NamespaceRegistry,
            extensions: PaperExtensions,
            config: ConfigManager,
        ) {
            BundledExtensionExtractor(plugin, log).extractAll()
            val data = plugin.dataFolder.toPath()
            val connections = PlayerLifecycleManager()
            val players = SessionPlayers(rt, scheduler, connections)
            val runtime = ExtensionRuntime(
                scope,
                plugin.pluginMeta.version,
                log,
                arenas = { mode ->
                    rt.requireService(ArenaManager::class.java).arenasOf(mode).map { it.id }
                },
                dataDirectory = data.resolve("extension-data"),
                services = mapOf(
                    ReadyRequests::class.java to ReadyRequests { view, member ->
                        rt.requireService(SessionRoster::class.java).toggle(view, member)
                    },
                ),
                namespaces = namespaces,
                connections = connections,
                playerEffects = players.presentation,
                hub = players::hub,
                disabledModes = { config.globalConfig.game.disabledModes },
                host = extensions,
                fileContext = EmptyCoroutineContext,
            )
            rt.putService(ExtensionRuntime::class.java, runtime)
            rt.putService(SessionRoster::class.java, SessionRoster(runtime, log, scope))
            rt.putService(PlayerLifecycleManager::class.java, runtime.connections)
            val startup = scope.future(start = CoroutineStart.UNDISPATCHED) {
                runtime.load(data.resolve("extensions"))
            }
            val descriptors = checkNotNull(startup.getNow(null)) {
                startup.cancel(false)
                "Extension startup suspended during plugin enable"
            }
            descriptors.forEach { log.info("[Extension] Enabled {} v{}", it.id.value, it.version) }
        }

        private fun install(module: IBootstrapModule) {
            installed += module
            runStage(module, StagePhase.LOAD)
        }

        @Synchronized
        fun reload(): CompletionStage<Unit> {
            if (reloadTask?.isDone == false) {
                return CompletableFuture.failedFuture(IllegalStateException("Reload in progress"))
            }
            val result = scope.future(start = CoroutineStart.UNDISPATCHED) {
                check(rt.ready) { "Plugin is not ready for reload" }
                val elapsed = measureTime { reloadRuntime() }
                log.info("[Bootstrap] Reloaded in {}ms.", elapsed.inWholeMilliseconds)
            }
            reloadTask = result
            return result.whenComplete { _, failure ->
                if (failure != null && rt.ready) log.error("[Bootstrap] Reload failed", failure)
            }.minimalCompletionStage()
        }

        private suspend fun reloadRuntime() {
            val runtime = rt.requireService(ExtensionRuntime::class.java)
            val settings = rt.requireService(SessionSettings::class.java)
            var restore = emptyList<Runnable>()
            runtime.coordinator.reload(
                prepare = { active ->
                    var prepared: PlayerSettings? = null
                    onGlobal {
                        restore = checkpoints()
                        installed.filterNot { it is MutationModule }.forEach {
                            runStage(it, StagePhase.RELOAD)
                        }
                        prepared = active?.let { settings.resolve(it).players }
                        installed.filterIsInstance<MutationModule>().forEach {
                            runStage(it, StagePhase.RELOAD)
                        }
                    }
                    prepared
                },
                rollback = { failure ->
                    if (rt.ready && restore.isNotEmpty()) {
                        onGlobal { rollback(restore, failure) }
                    }
                },
            ) { settings.resolve(it).players }
            onGlobal { players.restore(plugin.server.onlinePlayers) }
        }

        private suspend fun onGlobal(action: () -> Unit) {
            val task = scheduler.global(1) {
                check(rt.ready) { "Plugin disabled during reload" }
                action()
            }
            task.use {
                val outcome = it.completion().await()
                check(outcome == TaskResult.COMPLETED) { "Reload task ended with $outcome" }
            }
        }

        private fun rollback(restore: List<Runnable>, failure: Throwable) {
            for (action in restore) {
                try {
                    action.run()
                } catch (error: Throwable) {
                    if (error !== failure) failure.addSuppressed(error)
                }
            }
        }

        private fun checkpoints(): List<Runnable> {
            val jobs = rt.requireService(JobManager::class.java)
            val skills = rt.requireService(SkillRegistry::class.java)
            val previousJobs = jobs.registeredJobs()
            val previousSkills = skills.registeredSkills()
            return listOf(
                rt.requireService(ConfigManager::class.java).checkpoint(),
                I18n.checkpoint(),
                rt.requireService(ArenaManager::class.java).checkpoint(),
                rt.requireService(LobbyManager::class.java).checkpoint(),
                Runnable { jobs.replaceAllRegistered(previousJobs) },
                Runnable { skills.replaceAllRegistered(previousSkills) },
                rt.requireService(AbilityService::class.java).checkpoint(),
            )
        }

        private fun runStage(module: IBootstrapModule, stage: StagePhase) {
            val task = when (stage) {
                StagePhase.LOAD -> module.install(rt)
                StagePhase.START -> module.start(rt)
                StagePhase.RELOAD -> module.reload(rt)
                StagePhase.STOP -> module.stop(rt)
            } ?: return

            fun message(text: String?) {
                if (!text.isNullOrBlank()) log.info(
                    "[{}] [{}] {}",
                    stage.tag(),
                    module.name(),
                    text
                )
            }
            message(task.beginMessage())
            task.action().run()
            message(task.endMessage())
        }

        @Synchronized
        override fun close() {
            rt.ready = false
            reloadTask?.cancel(false)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { shutdown() }
        }

        private suspend fun shutdown() {
            val elapsed = measureTime {
                release("listeners") { PaperEventBridge.unregisterAll(plugin) }
                release("periodic tasks") { rt.cancelTrackedTasks() }
                release("game session and extensions") {
                    val runtime = rt.getService(ExtensionRuntime::class.java)
                    if (runtime == null) stopMutations() else runtime.close(::stopMutations)
                }
                installed.asReversed().filterNot {
                    it is MutationModule || it is DatabaseModule
                }.forEach(::stop)
                installed.filterIsInstance<DatabaseModule>().forEach(::stop)
                installed.clear()
                release("scheduler") { scheduler.close() }
                release("plugin scope") { scope.cancel() }
            }
            log.info("[Bootstrap] Disabled in {}ms.", elapsed.inWholeMilliseconds)
        }

        private fun stopMutations() {
            installed.filterIsInstance<MutationModule>().forEach(::stop)
        }

        private fun stop(module: IBootstrapModule) =
            release(module.name()) { runStage(module, StagePhase.STOP) }

        private inline fun release(name: String, action: () -> Unit) {
            try {
                action()
            } catch (failure: Throwable) {
                log.error("[Bootstrap] Failed to stop {}", name, failure)
            }
        }

    }

}
