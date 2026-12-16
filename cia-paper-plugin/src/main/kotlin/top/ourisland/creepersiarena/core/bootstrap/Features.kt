package top.ourisland.creepersiarena.core.bootstrap

import org.bukkit.event.Listener
import org.bukkit.plugin.java.JavaPlugin
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.economy.ICurrencyRegistry
import top.ourisland.creepersiarena.api.economy.IWalletService
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticService
import top.ourisland.creepersiarena.api.economy.store.IStoreRegistry
import top.ourisland.creepersiarena.api.economy.store.IStoreService
import top.ourisland.creepersiarena.api.game.death.IDeathResolutionRegistry
import top.ourisland.creepersiarena.api.game.mutation.IMutationRegistry
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.core.ability.AbilityContextFactory
import top.ourisland.creepersiarena.core.ability.AbilityGate
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.command.AdminRuntimeState
import top.ourisland.creepersiarena.core.command.CommandBindings
import top.ourisland.creepersiarena.core.command.handler.AdminHandlers
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.handler.PlayerHandlers
import top.ourisland.creepersiarena.core.command.handler.admin.*
import top.ourisland.creepersiarena.core.command.handler.player.*
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.permission.LuckPermsService
import top.ourisland.creepersiarena.core.command.service.LeaveService
import top.ourisland.creepersiarena.core.command.service.PlayerRequests
import top.ourisland.creepersiarena.core.command.service.config.ConfigCommandService
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.config.Translations
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.economy.CurrencyRegistry
import top.ourisland.creepersiarena.core.economy.WalletService
import top.ourisland.creepersiarena.core.economy.cosmetic.CosmeticRegistry
import top.ourisland.creepersiarena.core.economy.cosmetic.CosmeticService
import top.ourisland.creepersiarena.core.economy.store.*
import top.ourisland.creepersiarena.core.extension.debug.ExtensionDiagnostics
import top.ourisland.creepersiarena.core.extension.discovery.ComponentCatalog
import top.ourisland.creepersiarena.core.extension.loading.PaperExtensions
import top.ourisland.creepersiarena.core.extension.loading.PublishedContent
import top.ourisland.creepersiarena.core.game.GameSettings
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.core.game.death.*
import top.ourisland.creepersiarena.core.game.flow.PlayerStateRulesListener
import top.ourisland.creepersiarena.core.game.lobby.LobbyEntryListener
import top.ourisland.creepersiarena.core.game.lobby.LobbyManager
import top.ourisland.creepersiarena.core.game.lobby.LobbyService
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemCodec
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemFactory
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyUiListener
import top.ourisland.creepersiarena.core.game.mutation.MutationListener
import top.ourisland.creepersiarena.core.game.mutation.MutationRegistry
import top.ourisland.creepersiarena.core.game.mutation.MutationResetReason
import top.ourisland.creepersiarena.core.game.mutation.MutationService
import top.ourisland.creepersiarena.core.game.regeneration.RegenerationListener
import top.ourisland.creepersiarena.core.game.regeneration.RegenerationService
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.core.job.JobPreferences
import top.ourisland.creepersiarena.core.job.listener.SkillUiListener
import top.ourisland.creepersiarena.core.job.skill.SkillTickTask
import top.ourisland.creepersiarena.core.job.skill.runtime.InMemorySkillStateStore
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime
import top.ourisland.creepersiarena.core.job.skill.ui.SkillHotbarRenderer
import top.ourisland.creepersiarena.core.job.skill.ui.SkillItemCodec
import top.ourisland.creepersiarena.core.player.*
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.ParticipantSnapshot
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.game.runtime.ScaledTickAccumulator
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge
import top.ourisland.creepersiarena.paper.adapter.PaperScheduler
import top.ourisland.creepersiarena.paper.adapter.PlayerConnections
import top.ourisland.creepersiarena.paper.adapter.PlayerEvents
import top.ourisland.creepersiarena.paper.api.*
import java.util.concurrent.CompletionStage
import kotlinx.coroutines.CoroutineScope

internal class Features(
    private val plugin: JavaPlugin,
    private val tasks: PaperScheduler,
    private val scope: CoroutineScope,
    private val config: ConfigManager,
    private val database: JdbcDatabaseService,
    private val catalog: ComponentCatalog,
    private val runtime: ExtensionRuntime,
    private val roster: SessionRoster,
    namespaces: NamespaceRegistry,
    private val ready: () -> Boolean,
) {

    private val log = plugin.slF4JLogger
    private val translations = Translations(
        config.dataDir,
        log,
        config.globalConfig.lang
    )
    private val owner = namespaces.coreOwner()
    private val world = checkNotNull(plugin.server.worlds.firstOrNull()) {
        "No world has been loaded, cannot start the plugin."
    }
    val arenas = ArenaManager(world, log).apply { reload(config.arenaConfig) }
    private val lobbies = LobbyManager(world, log).apply { reload(config.globalConfig) }
    private val lobby = LobbyService(lobbies)

    init {
        CiaPermissions.registerAll(plugin)
        LuckPermsService.tryLoad(plugin, log)
    }

    val data = PlayerDataService(log, database)
    private val abilities = AbilityService(
        log,
        config.dataDir.resolve("config.yml"),
        roster,
        namespaces
    )
    private val gate = AbilityGate(
        abilities,
        AbilityContextFactory(roster)
    )

    init {
        val ids = listOf(
            CoreAbilities.DEATH_MESSAGES,
            CoreAbilities.DEATH_STATS,
            CoreAbilities.KILL_STREAK,
            CoreAbilities.DEATH_CLEANUP_PARTICIPANTS,
            CoreAbilities.RESPAWN_COUNTDOWN,
            CoreAbilities.SKILL_RUNTIME,
            CoreAbilities.SKILL_HOTBAR,
            CoreAbilities.SKILL_COOLDOWN,
        )
        abilities.registerAbility(
            owner,
            *ids.map(::SimpleAbility).toTypedArray()
        )
    }

    private val currencies = CurrencyRegistry(log, namespaces)
    private val wallet = WalletService(
        log,
        database,
        data,
        currencies,
        gate
    )
    private val stores = StoreRegistry(log, namespaces)
    private val storeService = StoreService(
        stores,
        StoreItemCodec(plugin),
        gate
    )
    private val purchases = StorePurchaseRepository(database, log)
    private val cosmetics = CosmeticRegistry(log, namespaces)
    private val cosmeticService = CosmeticService(
        log,
        database,
        data,
        cosmetics,
        gate
    )

    init {
        abilities.registerAbility(owner, SimpleAbility(CoreAbilities.CURRENCY))
        abilities.registerAbility(owner, SimpleAbility(CoreAbilities.STORE_UI))
        abilities.registerAbility(owner, SimpleAbility(CoreAbilities.COSMETIC_RUNTIME))
    }

    private val jobs = JobManager(namespaces)
    private val jobPreferences = JobPreferences(plugin, jobs, log)

    init {
        reloadJobs()
    }

    private val lobbyCodec = LobbyItemCodec(plugin)
    private val kits = LobbyItemService(
        LobbyItemFactory(lobbyCodec, jobs, translations),
        jobs,
        config
    )
    private val adminState = AdminRuntimeState()
    private val preferences = PlayerPreferenceService(log, database)
    private val languages = UserLanguageService(log, database)

    init {
        data.registerParticipant(wallet)
        data.registerParticipant(cosmeticService)
        data.registerParticipant(preferences)
        data.registerParticipant(languages)
    }

    private val skillCodec = SkillItemCodec(plugin)
    private val skillState = InMemorySkillStateStore()
    private val skills = SkillRegistry(namespaces, catalog::ownerOfJob).apply {
        replaceAllRegistered(catalog.registeredSkills())
    }
    private val skillRuntime = SkillRuntime(
        skills,
        skillState,
        { adminState.cooldownFactor },
        { config.skillConfig },
    )
    private val renderer = SkillHotbarRenderer(skillCodec, skillState, translations)
    val settings = GameSettings(config, arenas, lobby, jobs, abilities)
    private val deathRegistry = DeathResolutionRegistry(namespaces)
    private val attributions = DamageAttributionStore()
    private val deaths = DeathResolutionService(
        log,
        deathRegistry,
        attributions,
        DeathCleanupService(log, deathRegistry, gate),
        DeathStatsService(runtime.connections, gate, PersistentStatsRepository(database)),
        DeathMessageService(log, deathRegistry, tasks, gate),
        namespaces,
    )
    private val mutationRegistry = MutationRegistry(log, gate, namespaces)
    private val mutations = MutationService(
        log,
        { roster.active?.context },
        { roster.active?.snapshot() as? ParticipantSnapshot },
        { arenas[it]?.world() },
        gate,
        mutationRegistry,
    )
    private val regeneration = RegenerationService(
        log,
        tasks,
        roster,
        gate
    )

    init {
        abilities.registerAbility(owner, mutations)
        abilities.registerAbility(owner, regeneration)
    }

    private val skillTicks = SkillTickTask(
        roster, skills, skillRuntime, plugin, renderer,
        mutations::skillTickScale, mutations::maxLogicalStepsPerRun,
    )
    private val ticks = GameTicks(
        runtime,
        scope,
        log,
        mutations,
        attributions,
        ready
    )
    val sessionPlayers = SessionPlayers(
        runtime,
        log,
        lobby,
        kits,
        jobPreferences,
        deaths,
        tasks,
        runtime.connections,
    )
    val players = PlayerConnections(
        scope,
        tasks,
        runtime.coordinator,
        log,
        jobPreferences::load
    )

    fun publish() = PublishedContent(
        mapOf(
            IAbilityRegistry::class.java to abilities,
            IAbilityGate::class.java to gate,
            IAbilityAdmin::class.java to abilities,
            ICurrencyRegistry::class.java to currencies,
            IWalletService::class.java to wallet,
            IStoreRegistry::class.java to stores,
            IStoreService::class.java to storeService,
            PurchaseRecorder::class.java to PurchaseRecorder(purchases::recordPurchaseAsync),
            ICosmeticRegistry::class.java to cosmetics,
            ICosmeticService::class.java to cosmeticService,
            ParticleSettings::class.java to ParticleSettings(cosmeticService::viewerRadius),
            JobLookup::class.java to JobLookup(jobs::getJob),
            LobbyKits::class.java to kits,
            ISkillStateStore::class.java to skillState,
            SkillTicks::class.java to SkillTicks(skillTicks::nowTick),
            JobSkills::class.java to skills,
            SkillHotbar::class.java to SkillHotbar(renderer::render),
            SessionSettings::class.java to settings,
            AttributionTicks::class.java to AttributionTicks(attributions::currentTick),
            IDeathResolutionRegistry::class.java to deathRegistry,
            IMutationRegistry::class.java to mutationRegistry,
            IRestStateService::class.java to regeneration,
        ),
        listOf(
            jobs::clearOwner,
            skills::clearOwner,
            abilities::clearOwner,
            currencies::clearOwner,
            cosmetics::clearOwner,
            stores::clearOwner,
            mutationRegistry::clearOwner,
            deathRegistry::clearOwner,
        ),
    )

    fun bindListeners() {
        fun bind(listener: Listener) = PaperEventBridge.register(plugin, listener)
        bind(players)
        bind(
            PlayerEvents(
                runtime.connections,
                runtime.sessions::active,
                log,
                deaths
            )
        )
        bind(LobbyEntryListener(lobby, roster))
        bind(PlayerStateRulesListener(roster, lobby, config))
        bind(PlayerDataListener(data))
        bind(StoreClickListener(stores, storeService))
        bind(LobbyUiListener(lobbyCodec, roster))
        bind(
            SkillUiListener(
                roster,
                skillCodec,
                skillRuntime,
                plugin,
                skillTicks::nowTick,
                regeneration
            )
        )
        bind(MutationListener(mutations))
        bind(RegenerationListener(regeneration))
    }

    fun start(track: (Task) -> Unit) {
        fun repeat(period: Long, action: () -> Unit) {
            track(tasks.repeatTicks(period, period) { if (ready()) action() })
        }

        plugin.server.onlinePlayers.forEach { data.loadAsync(it.uniqueId, it.name) }
        repeat(1200, data::flushDirtyAsync)
        repeat(1, cosmeticService::tick)
        repeat(1, skillTicks::tick)
        repeat(1, mutations::tick)
        val scaled = ScaledTickAccumulator()
        repeat(1) {
            val steps = scaled.regenerationSteps(
                mutations.serverTickScale(), adminState.regenerationFactor,
                mutations.maxLogicalStepsPerRun(),
            )
            regeneration.tick(steps)
        }
        repeat(20, ticks::tick)
    }

    private fun reloadJobs() {
        val disabled = config.globalConfig.disabledJobs
        jobs.replaceAllRegistered(catalog.registeredJobs().filter {
            it.value.enabled() && it.value.id() !in disabled
        })
    }

    fun checkpoints(): List<() -> Unit> {
        val previousJobs = jobs.registeredJobs()
        val previousSkills = skills.registeredSkills()
        return listOf(
            config.checkpoint(),
            translations.checkpoint(),
            arenas.checkpoint(),
            lobbies.checkpoint(),
            abilities.checkpoint(),
            { jobs.replaceAllRegistered(previousJobs) },
            { skills.replaceAllRegistered(previousSkills) },
        )
    }

    fun reload(active: Creation?): PlayerSettings? {
        config.reloadAll()
        translations.reload(config.globalConfig.lang)
        arenas.reload(config.arenaConfig)
        lobbies.reload(config.globalConfig)
        mutations.deferResetWhilePreparing(abilities::reloadProviders)
        reloadJobs()
        skills.replaceAllRegistered(catalog.registeredSkills())
        regeneration.reloadConfig()
        val prepared = active?.let { settings.resolve(it).players }
        mutations.reset(MutationResetReason.RELOAD)
        mutations.reloadConfig()
        return prepared
    }

    fun stopMutations() = mutations.reset(MutationResetReason.PLUGIN_STOP)

    fun stop(release: (String, () -> Unit) -> Unit) {
        release("game clock", ticks::close)
        release("regeneration", regeneration::clearAll)
        release("death providers", deathRegistry::clear)
        release("attributions", attributions::clearAll)
    }

    fun commands(
        extensions: PaperExtensions,
        reload: () -> CompletionStage<Unit>,
    ): CommandBindings {
        val context = CommandHandlerContext()
        val replies = AdminReplies(tasks, log, ready)
        val requests = PlayerRequests(runtime.connections, roster, tasks, log, ready)
        val leave = LeaveService(requests)
        val diagnostics = ExtensionDiagnostics(plugin, extensions, catalog, jobs, skills, runtime)
        val playerHandlers = PlayerHandlers(
            PlayerHelpHandlers(context),
            PlayerGameHandlers(context, leave, jobs, requests),
            PlayerPreferenceHandlers(context, languages, preferences, cosmeticService),
            PlayerEconomyHandlers(context, wallet, currencies),
            PlayerStoreHandlers(context, stores, storeService),
            PlayerCosmeticHandlers(context, cosmeticService, cosmetics, preferences),
        )
        val adminHandlers = AdminHandlers(
            AdminSystemHandlers(
                context,
                config,
                translations,
                replies,
                reload
            ),
            GameAdminHandlers(
                context,
                runtime.coordinator,
                runtime::playerModes,
                { roster.active?.context?.mode },
                adminState,
                scope,
                arenas,
                config,
                replies,
                log,
            ),
            GameControlHandlers(
                context,
                adminState,
                regeneration,
                mutations,
                abilities
            ),
            AbilityAdminHandlers(context, gate, abilities),
            EconomyAdminHandlers(context, wallet, currencies),
            StoreAdminHandlers(context, stores, storeService),
            ExtensionAdminHandlers(context, diagnostics),
            ConfigAdminHandlers(
                ConfigCommandService(
                    context,
                    config,
                    translations,
                    abilities,
                    regeneration
                ),
            ),
            DatabaseAdminHandlers(context, replies, database),
        )
        return CommandBindings(
            playerHandlers,
            adminHandlers,
            jobs,
            runtime::playerModes,
            arenas,
            currencies,
            stores,
            cosmetics,
            abilities,
            extensions,
            config,
        )
    }

}
