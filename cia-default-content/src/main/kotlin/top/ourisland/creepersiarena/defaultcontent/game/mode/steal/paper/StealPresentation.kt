package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.*
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealEffect.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealRoundReason.*
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.paper.api.Msg
import top.ourisland.creepersiarena.paper.api.PaperTasks
import java.util.*
import java.util.concurrent.CompletableFuture

internal class StealPresentation(
    private val config: StealModeConfig,
    private val arena: StealArenaConfig,
    private val target: Int,
    private val lobby: StealLobbyUi,
    tasks: PaperTasks,
) {

    private val world = StealWorldEffects(tasks)
    private val bars = StealBossBars(config, world, target)

    fun close(): CompletableFuture<Void> {
        bars.clear()
        return world.settled().whenComplete { _, _ -> world.close() }
    }

    private fun Iterable<Player>.onPlayers(action: (Player) -> Unit) =
        forEach { world.player(it, action) }

    fun render(
        state: StealState,
        effects: List<StealEffect>,
        audience: List<Player>,
        selections: Map<UUID, LobbySelection>,
        ready: Set<UUID>,
    ): CompletableFuture<Void> {
        val score = state.score
        val teams = state.players.teams
        val participants = audience.filter { it.uniqueId in teams }

        fun broadcast(message: Component) =
            audience.onPlayers { Msg.send(it, message) }

        effects.forEach { effect ->
            when (effect) {
                is Barriers ->
                    world.fill(
                        arena.selectionBarriers,
                        if (effect.enabled) Material.BARRIER else Material.AIR,
                    )

                ResetOre ->
                    world.fill(
                        arena.redstoneBlocks,
                        Material.DEEPSLATE_REDSTONE_ORE
                    )

                is WaitingUi -> {
                    audience.onPlayers {
                        val selection = selections[it.uniqueId] ?: return@onPlayers
                        lobby.refreshWaiting(
                            it,
                            selection,
                            it.uniqueId in ready,
                            effect.ready,
                            effect.required,
                        )
                    }
                    bars.waiting(effect, audience)
                }

                is Bar -> {
                    val viewers = if (effect.stage is Stage.Selection) participants else audience
                    bars.active(effect, viewers)
                }

                StartCountdown ->
                    audience.onPlayers {
                        it.sound(Sound.ENTITY_PLAYER_LEVELUP)
                        val prefix = "✪ 游戏将在${config.startCountdownSeconds}秒内开始，"
                        val message =
                            if (it.uniqueId in ready)
                                text("${prefix}你将参与游戏", GREEN)
                            else
                                text("${prefix}你还未准备", RED)
                        Msg.actionBar(it, message)
                    }

                CancelCountdown ->
                    audience.onPlayers {
                        it.sound(Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO)
                        Msg.actionBar(
                            it,
                            text("✪ 已准备人数不足，需要更多玩家准备", RED)
                        )
                    }

                Hat ->
                    audience.onPlayers { it.sound(Sound.BLOCK_NOTE_BLOCK_HAT) }

                LockTeams ->
                    participants.onPlayers {
                        val team = teams.getValue(it.uniqueId)
                        Msg.send(
                            it,
                            text("你加入了", WHITE)
                                    .append(text(team.displayNameZh, team.color)),
                        )
                    }

                Spectate ->
                    audience.onPlayers(Player::observe)

                is Visit -> {
                    val point = arena.tourPoints[effect.index]
                    audience.onPlayers {
                        world.visit(it, point.location)
                        Msg.send(it, point.message)
                        it.sound(Sound.BLOCK_ENCHANTMENT_TABLE_USE, pitch = 0f)
                    }
                }

                Objective ->
                    participants.onPlayers {
                        objective(it, teams.getValue(it.uniqueId))
                    }

                SelectJobs -> {
                    participants.onPlayers { it.prepare(config.chooseJobSeconds) }
                    broadcast(
                        text("第", WHITE)
                                .append(text(score.round, YELLOW))
                                .append(text(" / ", WHITE))
                                .append(text(config.totalRound, AQUA))
                                .append(text(" 轮", WHITE))
                    )
                    broadcast(text("STEAL：准备阶段 ${config.chooseJobSeconds}s", AQUA))
                }

                StartRound -> {
                    participants.onPlayers { it.startRound() }
                    broadcast(text("STEAL：开局！回合时长 ${config.timePerRoundSeconds}s", RED))
                }

                is Warn -> {
                    val seconds = effect.remaining % 60
                    val suffix = if (seconds == 0) "" else "-${seconds}秒"
                    audience.onPlayers { it.sound(Sound.BLOCK_NOTE_BLOCK_CHIME, pitch = 2f) }
                    broadcast(text("还剩${effect.remaining / 60}分$suffix", YELLOW))
                }

                is Result -> {
                    participants.onPlayers { it.protect() }
                    reason(effect).forEach(::broadcast)
                    broadcast(
                        text("♨ 当前比分 ", WHITE)
                                .append(text(score.red, RED))
                                .append(text(" : ", WHITE))
                                .append(text(score.blue, BLUE))
                    )
                }

                Growl ->
                    audience.onPlayers { it.sound(Sound.ENTITY_ENDER_DRAGON_GROWL) }

                is Victory ->
                    audience.onPlayers { it.victory(effect.winner) }

                is Fireworks -> {
                    val online = audience.associateBy { it.uniqueId }
                    world.fireworks(effect.players.teams.keys.mapNotNull(online::get))
                }

                Cleanup ->
                    audience.onPlayers(Player::finishMatch)

                HideBars ->
                    bars.clear()

                ReturnToHub ->
                    Unit
            }
        }
        return world.settled()
    }

    private fun objective(player: Player, team: StealTeam) {
        val blue = team == StealTeam.BLUE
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
        val name = team.displayNameZh
        if (reason == null) {
            add(text("♕ ${name}因对方离场获得了胜利", team.color))
        } else {
            add(text("♕ $reason", WHITE))
            val suffix = when (result.reason) {
                BLUE_MINED, RED_TIMEOUT -> ""
                else -> "！"
            }
            add(text("♕ 本轮${name}获得了胜利$suffix", team.color))
        }
    }

    fun feedback(player: Player, decision: MiningRound.Decision, audience: List<Player>) {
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
                audience.onPlayers { Msg.send(it, message) }
            }
        }
    }

}
