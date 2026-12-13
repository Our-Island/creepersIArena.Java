package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.attribute.Attribute.MAX_HEALTH
import org.bukkit.block.BlockFace
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.arena.ArenaId
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.DeathResult
import top.ourisland.creepersiarena.api.game.flow.action.GameAction
import top.ourisland.creepersiarena.api.game.flow.decision.JoinDecision
import top.ourisland.creepersiarena.api.game.flow.decision.RespawnDecision
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.game.mode.GameRuntime
import top.ourisland.creepersiarena.api.game.mode.ModeLogic
import top.ourisland.creepersiarena.api.game.mode.context.*
import top.ourisland.creepersiarena.api.game.player.PlayerSession
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState.*
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.*
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIdentityTestSupport
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds.BATTLE
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds.STEAL
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.BattleDefinition
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.BattleGameplayListener
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.BattleMatch
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.BattleRespawnEffectsListener
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig.BlockCuboid
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam.BLUE
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam.RED
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.Ore
import top.ourisland.creepersiarena.paper.api.*

class ModeScenario(tasks: PaperTasks) : ActiveGameView, LobbyKits, IAbilityGate, IRestStateService {

    private val sessions = PlayerSessionStore()
    private val disabled = mutableSetOf<AbilityId>()
    private val runtime = GameRuntime(
        { error("Explicit mode settings required") },
        sessions
    ) {
        when (it) {
            JobLookup::class.java -> JobLookup { null }
            PlayerSkills::class.java -> PlayerSkills { emptyList() }
            SkillHotbar::class.java -> SkillHotbar { _, _, _ -> }
            SkillTicks::class.java -> SkillTicks { 0 }
            else -> this
        }
    }

    private var endpoint: ModeLogic.Events? = null
    private var interruptions = 0
    private var feedbackFailure: Throwable? = null
    private lateinit var anchor: Location
    private lateinit var red: Player
    private lateinit var blue: Player
    private lateinit var players: List<Player>
    private lateinit var game: GameSession

    private val respawns = BattleRespawnEffectsListener(
        tasks,
        this,
        this
    )
    private val inputs = ModeScenarioInputs()
    val listeners = listOf(
        BattleGameplayListener(this),
        respawns,
        StealGameplayListener(this, sessions, this),
        inputs
    )
    val running
        get() = endpoint != null

    private val activePhase
        get() = events(StealMatch::class.java)?.state?.phase?.name

    override fun active() =
        if (running) game else null

    override fun runtime() =
        runtime

    override fun <T : ModeLogic.Events> events(type: Class<T>): T? =
        endpoint
                ?.takeIf(type::isInstance)
                ?.let(type::cast)

    override fun contextBuilder(
        player: Player?,
        reason: String?
    ): AbilityContext.Builder =
        AbilityContext.builder().player(player).reason(reason)

    override fun contextForPlayer(
        player: Player?,
        reason: String?
    ): AbilityContext =
        contextBuilder(player, reason).build()

    override fun contextForGame(reason: String?) =
        contextForPlayer(null, reason)

    override fun config(abilityId: AbilityId) =
        object : IAbilityConfigView {
            override fun id() =
                abilityId

            override fun exists() =
                false

            override fun settingsSection() =
                null

            override fun section() =
                null
        }

    override fun isEnabled(abilityId: AbilityId, context: AbilityContext): Boolean {
        check(context.game === game && context.runtime === runtime)
        val sync = abilityId == STEAL_SELECTION_BARRIERS
                && context.reason == "steal_selection_barriers_sync"
        if (!sync)
            check(context.reason == abilityId.path().value())

        val expectedPhase = when (abilityId) {
            BATTLE_PROGRESS_FEEDBACK -> "BATTLE"
            STEAL_SPECTATOR_TOUR -> StealPhase.SPECTATOR_TOUR.name
            STEAL_CHOOSE_JOB_PHASE -> StealPhase.CHOOSE_JOB.name
            STEAL_ROUND_BOSSBAR, STEAL_OBJECTIVE_FEEDBACK -> StealPhase.ROUND_PLAYING.name
            STEAL_SELECTION_BARRIERS -> if (sync) activePhase else StealPhase.CHOOSE_JOB.name
            STEAL_WAITING_BOSSBAR, STEAL_CELEBRATION_BOSSBAR -> activePhase
            STEAL_CELEBRATION_FIREWORKS -> activePhase
            else -> null
        }

        check(context.phase == expectedPhase) {
            "Unexpected phase for $abilityId: ${context.phase}"
        }

        if (abilityId == BATTLE_PROGRESS_FEEDBACK)
            feedbackFailure?.let { throw it }
        return abilityId !in disabled
    }

    override fun applyHubKit(
        player: Player,
        session: PlayerSession,
        teams: List<TeamId>,
        showJobs: Boolean
    ) {
        check(!showJobs && teams == listOf(RED.id(), BLUE.id()))
        player.inventory.clear()
    }

    override fun applyJobSelectionKit(player: Player, session: PlayerSession) {
        check(session.state() == IN_GAME)
    }

    override fun breakRest(player: Player?, reason: String?) {
        check(player === blue && reason == "objective_action")
        interruptions++
    }

    override fun clearRest(player: Player?) =
        error("Unexpected rest reset")

    override fun clearAllRest() =
        error("Unexpected global rest reset")

    fun exercise(participants: List<Player>, location: Location) {
        DefaultContentIdentityTestSupport.install()
        players = participants
        red = players.first()
        blue = players.last()
        anchor = location
        try {
            battle()
            steal(enabled = true)
            steal(enabled = false)
            switchFeatures()
            StealPhase.entries.forEach(::departure)
        } finally {
            endpoint = null
            for (player in players) {
                sessions.remove(player)
                player.activePotionEffects.forEach { player.removePotionEffect(it.type) }
                player.gameMode = GameMode.ADVENTURE
            }
        }
    }

    fun beginRecovery() {
        start(BATTLE)
        val match = BattleMatch(
            runtime,
            game,
            BattleModeConfig.from(null)
        )
        endpoint = match
        for (player in players) {
            check(Bukkit.isOwnedByCurrentRegion(player))
            game.addPlayer(player.uniqueId)
            val data = sessions.get(player)
            data.state(IN_GAME)
            data.respawnSecondsRemaining(8)
        }
        disabled += setOf(BATTLE_RESPAWN_RECOVERY, BATTLE_RESPAWN_VISUALS)
        death(red, blue)
        check(match.respawns.isEmpty())
        disabled.remove(BATTLE_RESPAWN_RECOVERY)
        death(red, blue)
        sessions.get(red).state(RESPAWN)
        respawns.respawn(red)
        disabled.clear()
        death(blue, red)
        sessions.get(blue).state(RESPAWN)
        respawns.respawn(blue)
        match.leave(blue)
        check(match.respawns.keys == setOf(red.uniqueId))
    }

    fun checkRecovery(elapsed: Int) {
        check(players.all { Bukkit.isOwnedByCurrentRegion(it) })
        val match = checkNotNull(events(BattleMatch::class.java))
        fun Player.limit() = AttributeUtils.baseValue(this, MAX_HEALTH)
        check(blue.limit() == 20.0)
        when (elapsed) {
            4 -> check(red.limit() == 4.0)
            25 -> {
                check(red.limit() == 6.0 && red.hasPotionEffect(PotionEffectType.RESISTANCE))
                val task = checkNotNull(match.respawns[red.uniqueId]?.task)
                match.stop()
                check(task.completion().toCompletableFuture().getNow(null) == TaskResult.CANCELLED)
                check(red.limit() == 20.0 && match.respawns.isEmpty())
                check(!red.hasPotionEffect(PotionEffectType.RESISTANCE))
                AttributeUtils.setBaseValue(red, 12.0, MAX_HEALTH)
                red.health = 12.0
            }

            48 -> {
                check(red.limit() == 12.0)
                AttributeUtils.setBaseValue(red, 20.0, MAX_HEALTH)
                red.health = 20.0
                endpoint = null
                players.forEach(sessions::remove)
            }
        }
    }

    private fun start(mode: GameModeId) {
        val arena = ArenaInstance(
            ArenaId("probe"),
            "probe",
            mode,
            anchor,
            Region2D(anchor.world, Bounds2D(-10.0, 10.0, -10.0, 10.0)),
            emptyList(),
            emptyMap(),
            emptyMap(),
            IArenaConfigView.EMPTY
        )
        game = GameSession(mode, arena)
        players.forEach {
            sessions.remove(it)
            sessions.getOrCreate(it)
        }
        disabled.clear()
    }

    private fun death(victim: Player, killer: Player) {
        val result = DeathResult(
            victim,
            killer,
            DeathCauseId.combat("probe"),
            false,
            true,
            1,
            0,
            DeathMessageLabel.KILL
        )
        ArenaPlayerDeathResolvedEvent(victim, killer, result).callEvent()
    }

    private fun bars(count: Int) {
        for (player in players) check(player.activeBossBars().count() == count)
    }

    private fun battle() {
        start(BATTLE)
        val config = BattleModeConfig(
            600,
            8,
            2,
            true,
            true,
            100,
            true,
            null
        )
        val match = BattleMatch(runtime, game, config)
        endpoint = match
        val definition = BattleDefinition(match)
        for (player in players) {
            game.addPlayer(player.uniqueId)
            val data = sessions.get(player)
            data.state(IN_GAME)
            data.selectedTeam(TeamId.numbered(1))
            definition.onEnterGame(
                ModePlayerContext(
                    runtime,
                    game,
                    player,
                    data,
                    anchor
                )
            )
        }
        inputs.placement(blue, anchor.block, expected = true)
        inputs.attack(blue, red, expected = true)
        sessions.get(blue).state(HUB)
        inputs.attack(blue, red, expected = true)
        sessions.get(blue).state(IN_GAME)
        val event = BlockBreakEvent(anchor.block, blue)
        event.callEvent()
        check(event.isCancelled)
        death(red, blue)
        check(match.tick().isEmpty())
        bars(1)
        sessions.get(blue).selectedTeam(TeamId.numbered(2))
        inputs.attack(blue, red, expected = false)
        disabled += setOf(BATTLE_MAP_PROGRESS_ROTATION, BATTLE_BOSSBAR)
        val failure = IllegalStateException("Feedback unavailable")
        feedbackFailure = failure
        try {
            check(runCatching { match.kill(blue, red) }.exceptionOrNull() === failure)
        } finally {
            feedbackFailure = null
        }
        check(match.tick().single() is GameAction.Broadcast)
        disabled += BATTLE_PROGRESS_FEEDBACK
        death(red, blue)
        bars(0)
        check(match.tick().isEmpty())
        disabled.clear()
        death(blue, red)
        val actions = match.tick()
        check(actions.size == 3 && actions[0] is GameAction.Broadcast)
        check((actions[1] as GameAction.ToHub).players == game.players())
        check(actions[2] is GameAction.RotateArena && match.tick().isEmpty())
        match.stop()
        bars(0)
        players.forEach {
            definition.onLeave(LeaveContext(runtime, game, it, sessions.get(it)))
            check(sessions.get(it).modeData().isEmpty())
        }
    }

    private fun steal(enabled: Boolean) {
        start(STEAL)
        val ore = anchor.clone().add(2.0, 0.0, 0.0)
        val other = ore.clone().add(1.0, 0.0, 0.0)
        val wall = anchor.clone().add(4.0, 0.0, 0.0)
        check(listOf(ore, other, wall).all { Bukkit.isOwnedByCurrentRegion(it) })
        val fallback = anchor.clone().add(0.0, 8.0, 0.0)
        val defaults = StealArenaConfig.from(game.arena())
        check(defaults.tourPoints.size == 3 && defaults.spectatorFallback == fallback)
        val arena = StealArenaConfig(
            listOf(BlockCuboid(ore, other)),
            listOf(BlockCuboid(wall, wall)),
            emptyList(),
            null
        )
        val config = StealModeConfig(
            2,
            true,
            1,
            1,
            1,
            3,
            3,
            10,
            2,
            1,
            1,
            1,
            enabled,
            enabled
        )
        val match = StealMatch(runtime, game, config, arena)
        endpoint = match
        val flow = StealPlayerFlow(runtime, match, match.lobby)
        val data = sessions.get(blue)
        val lobby = ModeLobbyContext(runtime, blue, data)
        if (!enabled) disabled += setOf(
            STEAL_WAITING_BOSSBAR,
            STEAL_SPECTATOR_TOUR,
            STEAL_CHOOSE_JOB_PHASE,
            STEAL_SELECTION_BARRIERS,
            STEAL_ROUND_BOSSBAR,
            STEAL_OBJECTIVE_FEEDBACK,
            STEAL_CELEBRATION_BOSSBAR,
            STEAL_CELEBRATION_FIREWORKS
        )
        check(!flow.showJobSelector(lobby))
        check(match.tick().isEmpty())
        bars(if (enabled) 1 else 0)
        for (player in players) {
            inputs.ready(player, sessions.get(player))
            StealPlayerState.team(
                sessions.get(player),
                if (player === red) RED else BLUE
            )
        }
        match.tick()
        check(match.state.stage is Stage.Countdown)
        check(match.lobby.toggleReady(blue, game))
        match.tick()
        check(match.state.stage == Stage.Lobby)
        check(match.lobby.toggleReady(blue, game))
        match.tick()
        val entry = match.tick()
        check(match.team(blue.uniqueId) == BLUE && match.team(red.uniqueId) == RED)
        if (enabled) {
            check((entry.single() as GameAction.ToSpectate).where == fallback)
            check(players.all { it.gameMode == GameMode.SPECTATOR })
            check(match.state.stage is Stage.Tour)
            check(match.tick().single() is GameAction.EnterGame)
            check(wall.block.type == Material.BARRIER)
            enter(flow)
            check(flow.showJobSelector(lobby))
            inputs.attack(blue, red, expected = true)
            check(match.tick().single() is GameAction.EnterGame)
        } else check(entry.single() is GameAction.EnterGame)
        check(wall.block.type == Material.AIR)
        enter(flow)
        check(blue.inventory.getItem(6)?.type == Material.IRON_PICKAXE)
        check(red.inventory.getItem(6) == null)
        data.state(RESPAWN)
        check(flow.allowJobSelection(lobby) == enabled)
        data.state(IN_GAME)
        check(match.state.stage is Stage.Playing)
        inputs.attack(blue, red, expected = false)
        mine(match, ore, other, enabled)
        check(match.state.stage is Stage.Intermission && match.state.score.blue == 1)
        val previous = match.mining
        val token = checkNotNull(previous.miner(blue.uniqueId))
        val target = Ore(ore.world.uid, ore.blockX, ore.blockY, ore.blockZ)
        check(match.tick().single() is GameAction.EnterGame)
        check(match.mining !== previous && match.mining.score == 0)
        check(previous.claim(token, target) == MiningRound.Ineligible)
        if (enabled) {
            check(match.state.stage is Stage.Selection)
            check(match.mining.miner(blue.uniqueId) == null)
            check(match.tick().single() is GameAction.EnterGame)
        }
        check(match.mining.claim(token, target) == MiningRound.Ineligible)
        checkNotNull(match.mining.miner(blue.uniqueId))
        enter(flow)
        check(ore.block.type == Material.DEEPSLATE_REDSTONE_ORE)
        check(match.mining.score == 0)
        if (enabled) {
            death(red, blue)
            check(!match.isAlive(red.uniqueId) && match.mining.miner(red.uniqueId) == null)
            match.tick()
        } else {
            repeat(config.timePerRoundSeconds) { match.tick() }
            check(match.state.score.red == 1)
            check(match.tick().single() is GameAction.EnterGame)
            match.leave(red.uniqueId)
            match.tick()
        }
        check((match.state.stage as Stage.Final).winner == BLUE)
        fun rockets() =
            anchor.world.getNearbyEntities(anchor, 6.0, 6.0, 6.0).count { it is Firework }

        val before = rockets()
        check((match.tick().single() as GameAction.ToHub).players == game.players())
        check(rockets() - before == if (enabled) players.size else 0)
        check(match.state.stage == Stage.Lobby && match.mining.score == 0)
        check(match.participantIds().isEmpty())
        bars(0)
        for (player in players) {
            val session = sessions.get(player)
            check(session.modeData().isEmpty() && session.selectedTeam() == null)
            check(player.inventory.isEmpty)
        }
        match.stop()
        bars(0)
    }

    private fun switchFeatures() {
        start(STEAL)
        val wall = anchor.clone().add(4.0, 0.0, 0.0)
        check(Bukkit.isOwnedByCurrentRegion(wall))
        val arena = StealArenaConfig(
            emptyList(),
            listOf(BlockCuboid(wall, wall)),
            emptyList(),
            null
        )
        val config = StealModeConfig(
            2,
            true,
            1,
            1,
            3,
            1,
            3,
            1,
            1,
            1,
            3,
            0,
            true,
            false
        )
        val match = StealMatch(runtime, game, config, arena)
        endpoint = match
        val flow = StealPlayerFlow(runtime, match, match.lobby)
        val lobby = ModeLobbyContext(runtime, blue, sessions.get(blue))
        disabled += setOf(STEAL_SPECTATOR_TOUR, STEAL_CELEBRATION_FIREWORKS)
        players.forEach { check(match.lobby.toggleReady(it, game)) }
        check(!flow.showJobSelector(lobby))
        match.tick()
        check(match.tick().single() is GameAction.EnterGame)
        enter(flow)
        check(match.state.stage is Stage.Selection && wall.block.type == Material.BARRIER)
        check(flow.showJobSelector(lobby))
        match.tick()
        bars(1)
        disabled += setOf(STEAL_SELECTION_BARRIERS, STEAL_CHOOSE_JOB_PHASE)
        check(match.tick().isEmpty())
        check(match.state.stage.remaining == 1 && wall.block.type == Material.AIR)
        bars(0)
        check(match.tick().single() is GameAction.EnterGame)
        enter(flow)
        match.tick()
        bars(1)
        disabled += STEAL_ROUND_BOSSBAR
        match.tick()
        bars(0)
        match.tick()
        check(match.state.stage is Stage.Final)
        match.tick()
        bars(1)
        disabled += STEAL_CELEBRATION_BOSSBAR
        check(match.tick().isEmpty())
        bars(0)
        check(match.tick().single() is GameAction.ToHub)
        match.stop()
    }

    private fun departure(phase: StealPhase) {
        start(STEAL)
        disabled += STEAL_CELEBRATION_FIREWORKS
        val config = StealModeConfig(2, true, 1, 1, 1, 2, 1, 10, 2, 1, 1, 1, false, false)
        val arena = StealArenaConfig(emptyList(), emptyList(), emptyList(), null)
        val match = StealMatch(runtime, game, config, arena)
        endpoint = match
        val rules = StealRules(runtime, game, match)
        val definition = StealDefinition(match)
        val data = sessions.get(blue)
        val context = contextForPlayer(blue, "probe")
        for (player in players) {
            val session = sessions.get(player)
            val request = JoinContext(runtime, game, player, session, JoinSource.HUB_REQUEST)
            check(rules.onJoin(request) is JoinDecision.AttachToHub)
            game.addPlayer(player.uniqueId)
            StealPlayerState.team(session, if (player === red) RED else BLUE)
        }
        var steps = 0
        while (match.state.phase != phase) {
            check(++steps <= 10)
            match.tick()
        }
        val playing = phase == StealPhase.ROUND_PLAYING
        val rest = CoreAbilities.RESTING_REGENERATION
        val expected = if (playing) AbilityDecision.ALLOW else AbilityDecision.DENY
        check(definition.evaluateAbility(rest, context) == expected)
        check(definition.evaluateAbility(CoreAbilities.MUTATION, context) == AbilityDecision.DENY)
        val before = match.state
        data.state(IN_GAME)
        inputs.placement(blue, anchor.block, expected = !before.waiting)
        death(blue, red)
        if (playing) {
            check(!match.isAlive(blue.uniqueId) && match.mining.miner(blue.uniqueId) == null)
            check(definition.evaluateAbility(rest, context) == AbilityDecision.DENY)
            val respawn = rules.onRespawn(RespawnContext(runtime, game, blue, data))
            check((respawn as RespawnDecision.Spectate).where == anchor.clone().add(0.0, 8.0, 0.0))
            match.tick()
            check(match.state.score.red == 1)
        } else check(match.state === before)
        game.removePlayer(blue.uniqueId)
        rules.onLeave(LeaveContext(runtime, game, blue, data))
        check(blue.uniqueId !in match.participantIds() && data.modeData().isEmpty())
        if (phase == StealPhase.START_COUNTDOWN || phase == StealPhase.LOBBY) {
            match.tick()
            check(match.state.stage == Stage.Lobby)
        }
        if (phase == StealPhase.ROUND_CELEBRATION) {
            match.tick()
            check((match.state.stage as Stage.Final).winner == RED)
        }
        match.stop()
        bars(0)
    }

    private fun enter(flow: StealPlayerFlow) {
        for (player in players) {
            val data = sessions.get(player)
            data.state(IN_GAME)
            flow.onEnterGame(
                ModePlayerContext(
                    runtime,
                    game,
                    player,
                    data,
                    anchor
                )
            )
        }
    }

    private fun mine(match: StealMatch, ore: Location, other: Location, feedback: Boolean) {
        interruptions = 0
        blue.removePotionEffect(PotionEffectType.GLOWING)
        fun attempt(player: Player, location: Location, valid: Boolean) {
            val event = BlockBreakEvent(location.block, player)
            event.expToDrop = 4
            event.callEvent()
            check(event.isCancelled && event.isDropItems != valid)
            check(event.expToDrop == if (valid) 0 else 4)
        }
        anchor.block.setType(Material.REDSTONE_ORE, false)
        attempt(blue, anchor, false)
        anchor.block.setType(Material.AIR, false)
        ore.block.setType(Material.STONE, false)
        attempt(blue, ore, false)
        ore.block.setType(Material.DEEPSLATE_REDSTONE_ORE, false)
        val cancelled = BlockBreakEvent(ore.block, blue)
        cancelled.isCancelled = true
        cancelled.callEvent()
        check(cancelled.isDropItems && interruptions == 0)
        attempt(red, ore, true)
        check(ore.block.type == Material.DEEPSLATE_REDSTONE_ORE)
        attempt(blue, ore, true)
        check(ore.block.type == Material.AIR && interruptions == 1)
        check(blue.hasPotionEffect(PotionEffectType.GLOWING) == feedback)
        attempt(blue, other, true)
        check(other.block.type == Material.DEEPSLATE_REDSTONE_ORE && interruptions == 1)
        match.tick()
        check(match.state.stage.remaining == 2)
        bars(if (feedback) 1 else 0)
        PlayerInteractEvent(
            blue,
            Action.LEFT_CLICK_BLOCK,
            null,
            other.block,
            BlockFace.UP,
            EquipmentSlot.HAND
        ).callEvent()
        check(other.block.type == Material.AIR && interruptions == 2)
        check(match.mining.score == 2)
        match.tick()
    }

}
