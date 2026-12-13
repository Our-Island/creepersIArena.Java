package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.*
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.game.flow.action.GameAction
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealEffect.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.StealRoundReason.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.paper.api.Msg

internal class StealPresentation(
    private val match: StealMatch,
    private val target: Int
) {

    private val config = match.config
    private val arena = match.arena
    private val bars = StealBossBars()

    private fun participants() =
        match.participantIds()
                .mapNotNull(Bukkit::getPlayer)
                .filter { it.isOnline }

    fun render(effects: List<StealEffect>, audience: List<Player>): List<GameAction> {
        val actions = mutableListOf<GameAction>()
        val score = match.state.score
        val ids by lazy { audience.mapTo(linkedSetOf()) { it.uniqueId } }
        fun broadcast(message: Component) = audience.forEach { Msg.send(it, message) }

        for (effect in effects) {
            when (effect) {
                is Barriers ->
                    arena.setSelectionBarriers(effect.enabled)

                ResetOre ->
                    arena.resetRedstoneTargets()

                is WaitingUi ->
                    waiting(effect, audience)

                is Bar ->
                    showBar(effect, audience)

                StartCountdown ->
                    audience.forEach {
                        it.sound(Sound.ENTITY_PLAYER_LEVELUP)
                        val data = match.runtime.sessionStore().get(it)
                        val prefix = "✪ 游戏将在${config.startCountdownSeconds}秒内开始，"
                        val message =
                            if (StealPlayerState.ready(data))
                                text("${prefix}你将参与游戏", GREEN)
                            else
                                text("${prefix}你还未准备", RED)
                        Msg.actionBar(it, message)
                    }

                CancelCountdown ->
                    audience.forEach {
                        it.sound(Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO)
                        Msg.actionBar(
                            it,
                            text("✪ 已准备人数不足，需要更多玩家准备", RED)
                        )
                    }

                Hat ->
                    audience.forEach { it.sound(Sound.BLOCK_NOTE_BLOCK_HAT) }

                LockTeams ->
                    lock(audience)

                Spectate -> {
                    audience.forEach { it.observe() }
                    val point = arena.spectatorFallbackOrAnchor(match.session.arena())
                    actions += GameAction.ToSpectate(ids, point)
                }

                is Visit -> {
                    val point = arena.tourPoints[effect.index]
                    audience.forEach {
                        it.teleportAsync(point.location)
                        Msg.send(it, point.message)
                        it.sound(Sound.BLOCK_ENCHANTMENT_TABLE_USE, pitch = 0f)
                    }
                }

                Objective ->
                    audience.forEach {
                        val data = match.runtime.sessionStore().get(it)
                        if (StealPlayerState.participant(data) && match.team(it.uniqueId) != null)
                            objective(it)
                    }

                SelectJobs -> {
                    participants().forEach { it.prepare(config.chooseJobSeconds) }
                    broadcast(
                        text("第", WHITE)
                                .append(text(score.round, YELLOW))
                                .append(text(" / ", WHITE))
                                .append(text(config.totalRound, AQUA))
                                .append(text(" 轮", WHITE))
                    )
                    broadcast(text("STEAL：准备阶段 ${config.chooseJobSeconds}s", AQUA))
                    actions += GameAction.EnterGame(match.participantIds())
                }

                StartRound -> {
                    participants().forEach { it.startRound() }
                    broadcast(text("STEAL：开局！回合时长 ${config.timePerRoundSeconds}s", RED))
                    actions += GameAction.EnterGame(match.participantIds())
                }

                is Warn -> {
                    val seconds = effect.remaining % 60
                    val suffix = if (seconds == 0) "" else "-${seconds}秒"
                    audience.forEach { it.sound(Sound.BLOCK_NOTE_BLOCK_CHIME, pitch = 2f) }
                    broadcast(text("还剩${effect.remaining / 60}分$suffix", YELLOW))
                }

                is Result -> {
                    participants().forEach { it.protect() }
                    reason(effect).forEach(::broadcast)
                    broadcast(
                        text("♨ 当前比分 ", WHITE)
                                .append(text(score.red, RED))
                                .append(text(" : ", WHITE))
                                .append(text(score.blue, BLUE))
                    )
                }

                Growl ->
                    audience.forEach { it.sound(Sound.ENTITY_ENDER_DRAGON_GROWL) }

                is Victory ->
                    audience.forEach { it.victory(effect.winner) }

                is Fireworks ->
                    effect.players.teams.keys.asSequence()
                            .mapNotNull(Bukkit::getPlayer)
                            .filter { it.isOnline }
                            .filter { it.gameMode == GameMode.ADVENTURE }
                            .take(3)
                            .forEach { it.firework() }

                Cleanup ->
                    audience.forEach {
                        StealPlayerState.clear(match.runtime.sessionStore().get(it))
                        it.finishMatch()
                    }

                HideBars ->
                    bars.hideAllTracked()

                ReturnToHub ->
                    actions += GameAction.ToHub(ids)
            }
        }
        return actions
    }

    private fun waiting(effect: WaitingUi, audience: List<Player>) {
        audience.forEach {
            val data = match.runtime.sessionStore().get(it) ?: return@forEach
            match.lobby.refreshWaiting(
                it,
                data,
                effect.ready,
                effect.required
            )
        }

        if (effect.visible) {
            bars.showWaiting(
                audience,
                effect.ready,
                effect.required,
                maxOf(effect.required, audience.size),
                effect.seconds,
                config.startCountdownSeconds
            )
        } else {
            bars.hideWaiting(audience)
        }
    }

    private fun showBar(effect: Bar, audience: List<Player>) {
        val seconds = effect.stage.remaining
        with(bars) {
            when (effect.stage) {
                is Stage.Tour ->
                    if (effect.visible)
                        showSpectator(
                            audience,
                            seconds,
                            config.spectatorTourSeconds
                        )
                    else
                        hideSpectator(audience)

                is Stage.Selection ->
                    if (effect.visible)
                        showChooseJob(
                            participants(),
                            seconds,
                            config.chooseJobSeconds
                        )
                    else
                        hideChooseJob(participants())

                is Stage.Playing ->
                    if (effect.visible)
                        showRound(
                            audience,
                            seconds,
                            config.timePerRoundSeconds,
                            effect.mined,
                            target
                        )
                    else
                        hideRound(audience)

                is Stage.Intermission, is Stage.Final -> {
                    val final = effect.stage is Stage.Final
                    val total =
                        if (final)
                            config.gameEndCelebrationSeconds
                        else
                            config.roundCelebrationSeconds

                    if (effect.visible)
                        showCelebration(
                            audience,
                            seconds,
                            total,
                            final
                        )
                    else
                        hideCelebration(audience)
                }
            }
        }
    }

    private fun lock(audience: List<Player>) {
        audience.forEach {
            val data = match.runtime.sessionStore().get(it) ?: return@forEach
            val team = match.team(it.uniqueId)

            StealPlayerState.participant(data, team != null)
            StealPlayerState.alive(data, team != null)

            if (team == null) return@forEach

            match.session.addPlayer(it.uniqueId)
            StealPlayerState.team(data, team)
            Msg.send(
                it,
                text("你加入了", WHITE)
                        .append(text(team.displayNameZh(), team.color()))
            )
        }
    }

    private fun objective(player: Player) {
        val blue = match.team(player.uniqueId) == StealTeam.BLUE
        val goal =
            if (blue)
                "你作为蓝队一员，合作拆除${target}块红石矿即可获得胜利"
            else
                "你作为红队一员，合作守护红石矿即可获得胜利"
        val loss =
            if (blue)
                "如果时间内没有拆除足够红石矿则失败"
            else
                "如果被拆除了${target}块红石矿则失败"

        Msg.send(player, Component.empty())
        Msg.send(player, text(goal, GRAY))
        Msg.send(player, text(loss, GRAY))
    }

    private fun reason(result: Result): List<Component> = buildList {
        add(Component.empty())
        val reason = when (result.reason) {
            BLUE_MINED -> "蓝队拆除了足够的红石矿"
            RED_TIMEOUT -> "时间到，蓝队未能拆除足够的红石矿"
            RED_ELIMINATED -> "红队全部被击杀"
            BLUE_ELIMINATED -> "蓝队全部被击杀"
            BOTH_ELIMINATED -> "双方同时全部死亡！由于蓝队没有拆除足够的红石矿……"
            RED_LEFT, BLUE_LEFT, NO_PARTICIPANTS -> null
        }
        val team = result.winner
        val name = team.displayNameZh()
        if (reason == null) {
            add(text("♕ ${name}因对方离场获得了胜利", team.color()))
        } else {
            add(text("♕ $reason", WHITE))
            val suffix = when (result.reason) {
                BLUE_MINED, RED_TIMEOUT -> ""
                else -> "！"
            }
            add(text("♕ 本轮${name}获得了胜利$suffix", team.color()))
        }
    }

    fun feedback(player: Player, decision: MiningRound.Decision) {
        when (decision) {
            MiningRound.Ineligible ->
                Unit

            MiningRound.Defending ->
                Msg.actionBar(
                    player,
                    text("红队需要守护红石矿", RED)
                )

            is MiningRound.Cooling ->
                Msg.actionBar(
                    player,
                    text("铁镐冷却中：${decision.seconds}s", YELLOW)
                )

            is MiningRound.Claim -> {
                player.effect(PotionEffectType.GLOWING, 100, 0)
                player.sound(Sound.ITEM_TOTEM_USE, 0.2f, 0f)
                val message = text("☸ ", BLUE)
                        .append(player.displayName())
                        .append(text(" 拆除了一块红石矿 ( ", BLUE))
                        .append(text(decision.score, BLUE))
                        .append(text(" / $target )", BLUE))
                match.audience().forEach { Msg.send(it, message) }
            }
        }
    }

}
