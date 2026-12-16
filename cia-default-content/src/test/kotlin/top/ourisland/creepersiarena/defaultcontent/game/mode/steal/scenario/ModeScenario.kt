@file:Suppress("UnstableApiUsage")

package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.scenario

import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.attribute.Attribute.MAX_HEALTH
import org.bukkit.block.BlockFace
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.DeathResult
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_MAP_PROGRESS_ROTATION
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_PROGRESS_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_RECOVERY
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_VISUALS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CELEBRATION_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CELEBRATION_FIREWORKS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CHOOSE_JOB_PHASE
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_OBJECTIVE_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_ROUND_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SELECTION_BARRIERS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SPECTATOR_TOUR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_WAITING_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds.BATTLE
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds.STEAL
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper.BattleEffects
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper.BattleGameplayListener
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper.BattleRespawnEffectsListener
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig.BlockCuboid
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper.StealGameplayListener
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.Ore
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.Stage
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealPhase
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam.BLUE
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam.RED
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.PlayerState.*
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction.*
import top.ourisland.creepersiarena.game.runtime.player.Presentation
import top.ourisland.creepersiarena.paper.api.AttributeUtils
import top.ourisland.creepersiarena.paper.api.LobbyKits
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.point
import java.util.concurrent.CompletableFuture

class ModeScenario(private val tasks: PaperTasks) : LobbyKits, IAbilityGate, IRestStateService {

    private var stealSession: ModeScenarioSteal? = null
    private val disabled = mutableSetOf<AbilityId>()
    private var interruptions = 0
    private var feedbackFailure: Throwable? = null
    private lateinit var anchor: Location
    private lateinit var red: Player
    private lateinit var blue: Player
    private lateinit var players: List<Player>

    private var battleSession: ModeScenarioSession<BattleState>? = null
    private var cleanup: CompletableFuture<Void>? = null
    private val activeBattle = ActiveRoster { battleSession?.roster }
    private val respawns = BattleRespawnEffectsListener(
        tasks,
        activeBattle,
        this
    )
    private val inputs = ModeScenarioInputs()
    val listeners: List<Listener> = listOf(
        BattleGameplayListener(activeBattle),
        respawns,
        StealGameplayListener(
            { stealSession?.view },
            { _, member -> checkNotNull(stealSession).toggle(member) },
            this,
        ),
        inputs
    )
    val running: Boolean
        get() = stealSession != null || battleSession != null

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

    override fun contextForGame(reason: String?): AbilityContext =
        contextForPlayer(null, reason)

    override fun config(abilityId: AbilityId): IAbilityConfigView =
        object : IAbilityConfigView {
            override val id =
                abilityId

            override fun exists() =
                false

            override fun settingsSection() =
                null

            override val section =
                null
        }

    override fun isEnabled(abilityId: AbilityId?, context: AbilityContext?): Nothing =
        error("Unexpected live ability lookup for $abilityId")

    override fun applyHubKit(
        player: Player,
        selection: LobbySelection,
        teams: List<TeamId>,
        showJobs: Boolean
    ) {
        check(!showJobs && teams == listOf(RED.id, BLUE.id))
        player.inventory.clear()
    }

    override fun applyJobSelectionKit(player: Player, selection: LobbySelection) {
        check(stealSession?.member(player)?.state == IN_GAME)
    }

    override fun breakRest(player: Player?, reason: String?) {
        check(player === blue && reason == "objective_action")
        interruptions++
    }

    override fun clearRest(player: Player?): Nothing =
        error("Unexpected rest reset")

    override fun clearAllRest(): Nothing =
        error("Unexpected global rest reset")

    fun exercise(participants: List<Player>, location: Location) {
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
            stealSession?.close()
            stealSession = null
            battleSession = null
            for (player in players) {
                player.activePotionEffects.forEach { player.removePotionEffect(it.type) }
                player.gameMode = GameMode.ADVENTURE
            }
        }
    }

    private fun startBattle(balanced: Boolean): ModeScenarioSession<BattleState> {
        val config = BattleModeConfig(
            600,
            8,
            2,
            true,
            balanced,
            100,
            true,
            null
        )
        val match = ModeScenarioSession(
            BATTLE,
            BattleRules(config, emptyMap()),
            anchor,
            players
        )
        battleSession = match
        for ((index, player) in players.withIndex()) {
            check(Bukkit.isOwnedByCurrentRegion(player))
            match.act(player, SelectTeam(TeamId.numbered(1)))
            match.act(player, Join(JoinSource.HUB_REQUEST))
            val member = match.member(player)
            check(member.state == IN_GAME)
            check(member.team == TeamId.numbered(if (balanced) index + 1 else 1))
        }
        return match
    }

    fun beginRecovery() {
        val match = startBattle(balanced = true)
        match.configure(setOf(BATTLE_RESPAWN_RECOVERY, BATTLE_RESPAWN_VISUALS))
        for (player in players) {
            match.act(player, Death())
            death(player, if (player === red) blue else red)
            respawns.respawn(player)
            match.act(player, ObservedRespawn)
            check(match.member(player).state == RESPAWN)
        }
        match.configure(setOf(BATTLE_RESPAWN_VISUALS))
    }

    fun checkRecovery(elapsed: Int) {
        check(players.all { Bukkit.isOwnedByCurrentRegion(it) })
        val match = checkNotNull(battleSession)
        fun Player.limit() = AttributeUtils.baseValue(this, MAX_HEALTH)
        check(blue.limit() == 20.0)
        when (elapsed) {
            4 -> {
                check(red.limit() == 20.0)
                repeat(8) { match.step() }
                match.act(red, Death())
                death(red, blue)
                respawns.respawn(red)
                match.configure(emptySet())
                match.act(blue, Death())
                death(blue, red)
                respawns.respawn(blue)
                match.act(blue, ObservedRespawn)
                match.act(blue, Leave)
            }

            6 -> {
                check(red.limit() == 20.0)
                match.act(red, ObservedRespawn)
            }

            8 -> check(red.limit() == 4.0)
            29 -> {
                check(red.limit() == 6.0 && red.hasPotionEffect(PotionEffectType.RESISTANCE))
                cleanup = respawns.clear(match.roster.session())
            }

            33 -> {
                val restored = checkNotNull(cleanup)
                check(restored.isDone && !restored.isCompletedExceptionally)
                check(red.limit() == 20.0 && !red.hasPotionEffect(PotionEffectType.RESISTANCE))
                AttributeUtils.setBaseValue(red, 12.0, MAX_HEALTH)
                red.health = 12.0
            }

            52 -> {
                check(red.limit() == 12.0)
                AttributeUtils.setBaseValue(red, 20.0, MAX_HEALTH)
                red.health = 20.0
                battleSession = null
                cleanup = null
            }
        }
    }

    private fun startSteal(
        config: StealModeConfig,
        arena: StealArenaConfig,
    ): ModeScenarioSteal {
        disabled.clear()
        return ModeScenarioSteal(anchor, players, config, arena, this, tasks).also {
            stealSession = it
        }
    }

    private fun stopSteal() {
        checkNotNull(stealSession).close()
        stealSession = null
        bars(0)
    }

    private fun death(victim: Player, killer: Player) {
        val result = DeathResult(
            victim = victim,
            killer = killer,
            causeId = DeathCauseId.combat("probe"),
            selfKill = false,
            hasKiller = true,
            killerStreakAfterKill = 1,
            victimStreakBeforeDeath = 0,
            label = DeathMessageLabel.KILL
        )
        ArenaPlayerDeathResolvedEvent(victim, killer, result).callEvent()
    }

    private fun bars(count: Int) {
        for (player in players) check(player.activeBossBars().count() == count)
    }

    private fun battle() {
        val match = startBattle(balanced = false)
        val session = match.roster.session()
        val display = BattleEffects { connection, action ->
            feedbackFailure?.let { throw it }
            val viewer = players.single { it.uniqueId == connection.player.value }
            check(match.member(viewer).connection == connection)
            check(Bukkit.isOwnedByCurrentRegion(viewer))
            action(viewer)
            CompletableFuture.completedFuture(null)
        }

        fun tick(): List<BattleEffect.Display> {
            val effects = match.step().filterIsInstance<BattleDisplay>()
            for (effect in effects) {
                val delivery = display.display(session, effect)
                check(delivery.isDone && !delivery.isCompletedExceptionally)
            }
            return effects.map { it.action }
        }

        inputs.placement(blue, anchor.block, expected = true)
        inputs.attack(blue, red, expected = true)
        match.act(blue, Leave)
        inputs.attack(blue, red, expected = true)
        match.act(blue, SelectTeam(TeamId.numbered(2)))
        match.act(blue, Join(JoinSource.HUB_REQUEST))
        inputs.attack(blue, red, expected = false)
        val event = BlockBreakEvent(anchor.block, blue)
        event.callEvent()
        check(event.isCancelled)
        check(tick() == listOf(BattleEffect.ShowBar))
        bars(1)

        val off = setOf(BATTLE_MAP_PROGRESS_ROTATION, BATTLE_BOSSBAR)
        match.configure(off)
        val killer = match.member(blue).participation
        val effects = match.act(red, Death(killer))
        val feedback = effects.filterIsInstance<BattleProgress>().single()
        check(feedback.recipient == killer)
        val failure = IllegalStateException("Feedback unavailable")
        feedbackFailure = failure
        try {
            check(runCatching { display.progress(feedback) }.exceptionOrNull() === failure)
        } finally {
            feedbackFailure = null
        }
        match.act(red, ObservedRespawn)
        check(tick() == listOf(BattleEffect.HideBar, BattleEffect.Announce))
        bars(0)
        repeat(7) { check(tick() == listOf(BattleEffect.HideBar)) }
        check(match.member(red).state == IN_GAME)
        match.configure(off + BATTLE_PROGRESS_FEEDBACK)
        check(match.act(red, Death(killer)).none { it is BattleProgress })
        match.act(red, ObservedRespawn)
        check(tick() == listOf(BattleEffect.HideBar))
        match.configure(emptySet())
        check(tick() == listOf(BattleEffect.ShowBar, BattleEffect.HideBar, BattleEffect.Result))
        check(match.roster.mode.rotating)
        check(players.all { match.member(it).participation == null })
        bars(0)
        battleSession = null
    }

    private fun steal(enabled: Boolean) {
        val ore = anchor.clone().add(2.0, 0.0, 0.0)
        val other = ore.clone().add(1.0, 0.0, 0.0)
        val wall = anchor.clone().add(4.0, 0.0, 0.0)
        check(listOf(ore, other, wall).all { Bukkit.isOwnedByCurrentRegion(it) })
        val fallback = anchor.clone().add(0.0, 8.0, 0.0)
        val defaults = StealArenaConfig.from(
            ArenaInstance(
                ArenaId("probe"),
                "probe",
                STEAL,
                anchor,
                Region2D(anchor.world, Bounds2D(-10.0, 10.0, -10.0, 10.0)),
                emptyList(),
                emptyMap(),
                emptyMap(),
                IArenaConfigView.EMPTY,
            )
        )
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
        val match = startSteal(config, arena)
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
        match.configure(disabled)
        check(!match.roster.showJobs(match.member(blue)))
        match.tick()
        bars(if (enabled) 1 else 0)
        for (player in players) {
            inputs.ready(player, match)
            match.act(player, SelectTeam(if (player === red) RED.id else BLUE.id))
        }
        match.tick()
        check(match.state.stage is Stage.Countdown)
        match.toggle(match.member(blue))
        match.tick()
        check(match.state.stage == Stage.Lobby)
        match.toggle(match.member(blue))
        match.tick()
        val entry = match.tick()
        check(match.state.players.teams[blue.uniqueId] == BLUE)
        check(match.state.players.teams[red.uniqueId] == RED)
        if (enabled) {
            val transfers = entry.filterIsInstance<Presentation.Transfer>()
            check(transfers.size == players.size && transfers.all { it.point == fallback.point() })
            check(players.all { it.gameMode == GameMode.SPECTATOR })
            check(match.state.stage is Stage.Tour)
            match.tick()
            check(wall.block.type == Material.BARRIER)
            check(match.roster.showJobs(match.member(blue)))
            inputs.attack(blue, red, expected = true)
            match.tick()
        }
        check(wall.block.type == Material.AIR)
        check(blue.inventory.getItem(6)?.type == Material.IRON_PICKAXE)
        check(red.inventory.getItem(6) == null)
        check(match.roster.showJobs(match.member(blue).copy(state = RESPAWN)) == enabled)
        check(match.state.stage is Stage.Playing)
        inputs.drag(blue, 0, false)
        inputs.attack(blue, red, expected = false)
        val previous = checkNotNull(match.round)
        val token = checkNotNull(previous.miner(blue.uniqueId))
        val target = Ore(ore.world.uid, ore.blockX, ore.blockY, ore.blockZ)
        mine(match, ore, other, enabled)
        check(match.state.stage is Stage.Intermission && match.state.score.blue == 1)
        check(previous.claim(token, target) == MiningRound.Ineligible)
        match.tick()
        if (enabled) {
            check(match.state.stage is Stage.Selection && match.round == null)
            match.tick()
        }
        val next = checkNotNull(match.round)
        check(next !== previous && next.score == 0)
        check(next.claim(token, target) == MiningRound.Ineligible)
        checkNotNull(next.miner(blue.uniqueId))
        check(ore.block.type == Material.DEEPSLATE_REDSTONE_ORE)
        if (enabled) {
            match.act(red, Death(match.member(blue).participation))
            check(red.uniqueId !in match.state.players.alive)
            check(next === match.round && next.miner(red.uniqueId) == null)
            match.act(red, ObservedRespawn)
            match.tick()
        } else {
            repeat(config.timePerRoundSeconds) { match.tick() }
            check(match.state.score.red == 1)
            match.tick()
            match.act(red, Leave)
            match.tick()
        }
        check((match.state.stage as Stage.Final).winner == BLUE)
        fun rockets() =
            anchor.world.getNearbyEntities(anchor, 6.0, 6.0, 6.0).count { it is Firework }

        val before = rockets()
        match.tick()
        check(rockets() - before == if (enabled) players.size else 0)
        check(match.state.stage == Stage.Lobby && match.round == null)
        bars(0)
        for (player in players) {
            val member = match.member(player)
            check(member.state == HUB && member.participation == null && member.team == null)
            check(player.inventory.isEmpty)
        }
        stopSteal()
    }

    private fun switchFeatures() {
        val wall = anchor.clone().add(4.0, 0.0, 0.0)
        check(Bukkit.isOwnedByCurrentRegion(wall))
        val arena = StealArenaConfig(
            emptyList(),
            listOf(BlockCuboid(wall, wall)),
            emptyList(),
            null
        )
        val config = StealModeConfig(
            minPlayerToStart = 2,
            dynamicReadyRequirement = true,
            startCountdownSeconds = 1,
            spectatorTourSeconds = 1,
            chooseJobSeconds = 3,
            totalRound = 1,
            timePerRoundSeconds = 3,
            targetMineCount = 1,
            scoreToWin = 1,
            roundCelebrationSeconds = 1,
            gameEndCelebrationSeconds = 3,
            mineCooldownSeconds = 0,
            allowLobbyJobSelection = true,
            allowRespawnJobSelection = false
        )
        val match = startSteal(config, arena)
        disabled += setOf(STEAL_SPECTATOR_TOUR, STEAL_CELEBRATION_FIREWORKS)
        match.configure(disabled)
        players.forEach { match.toggle(match.member(it)) }
        check(!match.roster.showJobs(match.member(blue)))
        repeat(2) { match.tick() }
        check(match.state.stage is Stage.Selection && wall.block.type == Material.BARRIER)
        check(match.roster.showJobs(match.member(blue)))
        match.tick()
        bars(1)
        disabled += setOf(STEAL_SELECTION_BARRIERS, STEAL_CHOOSE_JOB_PHASE)
        match.configure(disabled)
        match.tick()
        check(match.state.stage.remaining == 1 && wall.block.type == Material.AIR)
        bars(0)
        repeat(2) { match.tick() }
        bars(1)
        disabled += STEAL_ROUND_BOSSBAR
        match.configure(disabled)
        match.tick()
        bars(0)
        match.tick()
        check(match.state.stage is Stage.Final)
        match.tick()
        bars(1)
        disabled += STEAL_CELEBRATION_BOSSBAR
        match.configure(disabled)
        match.tick()
        bars(0)
        match.tick()
        check(players.all { match.member(it).state == HUB })
        stopSteal()
    }

    private fun departure(phase: StealPhase) {
        val config = StealModeConfig(
            minPlayerToStart = 2,
            dynamicReadyRequirement = true,
            startCountdownSeconds = 1,
            spectatorTourSeconds = 1,
            chooseJobSeconds = 1,
            totalRound = 2,
            timePerRoundSeconds = 1,
            targetMineCount = 10,
            scoreToWin = 2,
            roundCelebrationSeconds = 1,
            gameEndCelebrationSeconds = 1,
            mineCooldownSeconds = 1,
            allowLobbyJobSelection = false,
            allowRespawnJobSelection = false
        )
        val arena = StealArenaConfig(
            emptyList(),
            emptyList(),
            emptyList(),
            null
        )
        val match = startSteal(config, arena)
        match.configure(setOf(STEAL_CELEBRATION_FIREWORKS))
        for (player in players) {
            match.act(player, Join(JoinSource.HUB_REQUEST))
            check(match.member(player).state == HUB && match.member(player).participation != null)
            match.act(player, SelectTeam(if (player === red) RED.id else BLUE.id))
        }
        var steps = 0
        while (match.state.phase != phase) {
            check(++steps <= 10)
            match.tick()
        }
        val playing = phase == StealPhase.ROUND_PLAYING
        val rest = CoreAbilities.RESTING_REGENERATION
        val expected = if (playing) AbilityDecision.ALLOW else AbilityDecision.DENY
        fun ability(id: AbilityId) = match.roster.ability(match.member(blue), id)
        check(ability(rest) == expected)
        check(ability(CoreAbilities.MUTATION) == AbilityDecision.DENY)
        val fighter = match.member(blue).state == IN_GAME
        inputs.placement(blue, anchor.block, expected = fighter && !match.state.waiting)
        if (playing) {
            match.act(blue, Death(match.member(red).participation))
            check(blue.uniqueId !in match.state.players.alive)
            check(match.round?.miner(blue.uniqueId) == null)
            check(ability(rest) == AbilityDecision.DENY)
            val plan = match.roster.respawnPlan(match.member(blue))
            check(plan.point == anchor.clone().add(0.0, 8.0, 0.0).point())
            match.act(blue, RespawnAt(plan))
            match.tick()
            check(match.state.score.red == 1)
        }
        match.act(blue, Leave)
        check(match.member(blue).participation == null && match.member(blue).team == null)
        if (phase == StealPhase.START_COUNTDOWN || phase == StealPhase.LOBBY) {
            match.tick()
            check(match.state.stage == Stage.Lobby)
        }
        if (phase == StealPhase.ROUND_CELEBRATION) {
            match.tick()
            check((match.state.stage as Stage.Final).winner == RED)
        }
        stopSteal()
    }

    private fun mine(
        match: ModeScenarioSteal,
        ore: Location,
        other: Location,
        feedback: Boolean
    ) {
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
        check(match.round?.score == 2)
        match.tick()
    }

}
