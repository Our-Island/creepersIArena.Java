package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.ability.IAbilityRegistry
import top.ourisland.creepersiarena.api.ability.SimpleAbility
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.store.IStoreService
import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo
import top.ourisland.creepersiarena.api.game.death.DeathCleanupParticipantId
import top.ourisland.creepersiarena.api.game.death.DeathMessageProviderId
import top.ourisland.creepersiarena.api.game.death.DeathResolverId
import top.ourisland.creepersiarena.api.game.death.IDeathResolutionRegistry
import top.ourisland.creepersiarena.api.game.mutation.IMutationRegistry
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.*
import top.ourisland.creepersiarena.defaultcontent.economy.DefaultCurrencies
import top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle.DefaultParticleCosmetics
import top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle.ParticlePreviewDisplayService
import top.ourisland.creepersiarena.defaultcontent.economy.store.DefaultParticleStore
import top.ourisland.creepersiarena.defaultcontent.economy.store.DefaultParticleStoreAccessListener
import top.ourisland.creepersiarena.defaultcontent.game.death.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealEffects
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealFrame
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealGameplayListener
import top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime.AcceleratedTimeMutationEffect
import top.ourisland.creepersiarena.defaultcontent.job.listener.SkillImplementationListener
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinCombatUtils
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.extension.api.LoadOrder
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.paper.api.*
import top.ourisland.creepersiarena.paper.api.PaperContent.Installation.*

@CiaExtensionInfo(
    id = "cia-default-content",
    namespace = "cia",
    name = "CreepersIArena Default Content",
    apiVersion = 2,
    authors = ["Our Island", "Chiloven945", "xqysp"],
    loadOrder = LoadOrder.EARLY,
)
class DefaultContentExtension : ICiaExtension {

    private lateinit var steal: StealEffects
    private lateinit var recovery: BattleRespawnEffectsListener

    override fun onLoad(context: ExtensionContext): ExtensionDefinition {
        val paper = context.requireService(PaperContent::class.java)
        val resources = buildList {
            fun request(path: String, installation: PaperContent.Installation) {
                add(path)
                paper.resource(path, path.removePrefix("default-content/"), installation)
            }

            request("default-content/config.yml", MERGE_YAML)
            request("default-content/arena.yml", MERGE_YAML)
            request("default-content/skill.yml", COPY_IF_MISSING)
            request("default-content/death-messages.yml", COPY_IF_MISSING)
            request("lang/en_us.properties", MERGE_PROPERTIES)
            request("lang/zh_cn.properties", MERGE_PROPERTIES)
        }
        paper.components(javaClass.packageName)
        val battle = BattleEffects(
            context.requireService(PaperTasks::class.java),
            context.requireService(SessionData::class.java),
        )
        val modes = context.requireService(PlayerModes::class.java)
        val battleMode = modes.define(DefaultModeIds.BATTLE) { creation ->
            val settings = context.requireService(SessionSettings::class.java).resolve(creation)
            val rules = BattleRules(BattleModeConfig.from(settings.config), settings.spawns)
            PlayerModeConfig(settings.players, rules)
        }
        steal = StealEffects(context)
        return ExtensionDefinition(
            modes = listOf(battleMode, steal.mode),
            skills = emptyList(),
            effects = battle.bindings + steal.binding,
            requiredEffects = listOf(
                BattleDisplay::class.java,
                BattleProgress::class.java,
                StealFrame::class.java,
            ),
            resources = resources,
            tickObserver = steal::capture,
            sessionCleanup = { creation, _ ->
                when (creation.mode) {
                    DefaultModeIds.STEAL -> steal.clear(creation.session)
                    else -> java.util.concurrent.CompletableFuture.allOf(
                        battle.clear(creation.session),
                        recovery.clear(creation.session),
                    )
                }
            },
        )
    }

    override fun onEnable(context: ExtensionContext) {
        val paper = context.requireService(PaperContent::class.java)
        val plugin = paper.plugin()
        val sessions = context.requireService(ActiveRoster::class.java)
        val skills = context.requireService(ISkillStateStore::class.java)
        val ticks = context.requireService(SkillTicks::class.java)
        val rest = context.service(IRestStateService::class.java)
        val tasks = context.requireService(PaperTasks::class.java)
        val config = plugin.dataFolder.toPath().resolve("config.yml")

        context.listen(
            PlayerInventoryUpdate::class.java,
            DefaultInventory(context)::update
        )
        BuiltinCombatUtils.installSessions(sessions)
        context.registerAbilities(paper)
        context.requireService(IMutationRegistry::class.java).registerMutation(
            paper.owner(),
            AcceleratedTimeMutationEffect(plugin, plugin.slF4JLogger),
        )
        context.registerDeathContent(paper, sessions, skills, tasks)
        DefaultCurrencies.register(context)
        DefaultParticleCosmetics.register(context)
        DefaultParticleStore.register(context)

        val gate = context.requireService(IAbilityGate::class.java)
        recovery = BattleRespawnEffectsListener(tasks, sessions, gate)
        val previews = ParticlePreviewDisplayService(
            plugin,
            gate,
            context.requireService(ICosmeticRegistry::class.java),
            config,
        )
        context.own(previews::stop)
        previews.start()
        paper.listen(
            SkillEntities,
            SkillImplementationListener(
                sessions,
                skills,
                ticks
            ),
            BuiltinKillFeedbackService(sessions, tasks),
            BattleGameplayListener(sessions),
            recovery,
            StealGameplayListener(
                steal::current,
                context.requireService(ReadyRequests::class.java),
                rest,
            ),
            DefaultParticleStoreAccessListener(
                context.requireService(IStoreService::class.java),
                gate,
                config,
            ),
        )
    }

    override fun onDisable(context: ExtensionContext) = Unit

    private fun ExtensionContext.registerAbilities(paper: PaperContent) {
        val registry = requireService(IAbilityRegistry::class.java)
        listOf(
            BATTLE_RESPAWN_RECOVERY,
            BATTLE_RESPAWN_VISUALS,
            BATTLE_BOSSBAR,
            BATTLE_MAP_PROGRESS_ROTATION,
            BATTLE_PROGRESS_FEEDBACK,
            KILL_FEEDBACK,
            BUILTIN_DEATH_CLEANUP,
            STEAL_WAITING_BOSSBAR,
            STEAL_SPECTATOR_TOUR,
            STEAL_CHOOSE_JOB_PHASE,
            STEAL_ROUND_BOSSBAR,
            STEAL_CELEBRATION_BOSSBAR,
            STEAL_SELECTION_BARRIERS,
            STEAL_OBJECTIVE_FEEDBACK,
            STEAL_CELEBRATION_FIREWORKS,
            PARTICLE_STORE,
            PARTICLE_COSMETICS,
            PARTICLE_PREVIEW_DISPLAYS,
        ).forEach { registry.registerAbility(paper.owner(), SimpleAbility(it)) }
    }

    private fun ExtensionContext.registerDeathContent(
        paper: PaperContent,
        sessions: ActiveRoster,
        skills: ISkillStateStore,
        tasks: PaperTasks,
    ) {
        val ticks = service(AttributionTicks::class.java)
        val messages = BuiltinDeathMessageCatalog.load(
            paper.plugin().dataFolder.toPath().resolve("death-messages.yml"),
            DefaultContentExtension::class.java.classLoader,
        )
        val registry = requireService(IDeathResolutionRegistry::class.java)
        registry.registerResolver(
            paper.owner(),
            DeathResolverId.parse("cia:builtin_death_causes"),
            BuiltinDeathCauseResolver(sessions) { ticks?.currentTick() ?: 0L },
        )
        registry.registerMessageProvider(
            paper.owner(),
            DeathMessageProviderId.parse("cia:builtin_death_messages"),
            BuiltinDeathMessageProvider(messages),
        )
        registry.registerCleanupParticipant(
            paper.owner(),
            DeathCleanupParticipantId.parse("cia:builtin_death_cleanup"),
            BuiltinDeathCleanupParticipant(skills, tasks),
        )
    }

}
