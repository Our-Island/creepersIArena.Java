package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.attribute.Attribute
import top.ourisland.creepersiarena.api.game.flow.decision.JoinDecision
import top.ourisland.creepersiarena.api.game.flow.decision.RespawnDecision
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.game.mode.IModePlayerFlow
import top.ourisland.creepersiarena.api.game.mode.IModeRules
import top.ourisland.creepersiarena.api.game.mode.IModeTimeline
import top.ourisland.creepersiarena.api.game.mode.context.*
import top.ourisland.creepersiarena.defaultcontent.DefaultContentRuntimeIdentity
import top.ourisland.creepersiarena.defaultcontent.DefaultLoadoutService
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds
import top.ourisland.creepersiarena.game.api.player.Point
import top.ourisland.creepersiarena.paper.api.*

internal class BattleDefinition(private val match: BattleMatch) :
    IModeRules, IModeTimeline, IModePlayerFlow {

    private val config = match.config
    private val policy = BattlePlayerPolicy(config)
    private val participant = DefaultContentRuntimeIdentity.sessionData()
            .key("battle/participant", Boolean::class.javaObjectType)
    private val kit = with(match.runtime) {
        DefaultLoadoutService(
            requireService(JobLookup::class.java),
            requireService(PlayerSkills::class.java),
            requireService(SkillHotbar::class.java),
            requireService(SkillTicks::class.java)::nowTick
        )
    }

    override fun type(): GameModeId =
        DefaultModeIds.BATTLE

    override fun tick(ctx: TickContext) =
        match.tick()

    override fun onStop(ctx: TickContext) =
        match.stop()

    override fun onJoin(ctx: JoinContext): JoinDecision =
        when {
            ctx.fromHubRequest() -> JoinDecision.EnterGame()
            else -> JoinDecision.ToHub()
        }

    override fun onLeave(ctx: LeaveContext) {
        match.leave(ctx.player())
        ctx.session()?.remove(participant)
    }

    override fun onRespawn(ctx: RespawnContext): RespawnDecision =
        if (ctx.session() != null && ctx.player().uniqueId in match.session.players())
            RespawnDecision.RespawnLobbyCountdown(config.respawnTimeSeconds)
        else
            RespawnDecision.Hub()

    override fun allowHubEntrance(ctx: ModeLobbyContext) =
        config.entranceEnabled

    override fun selectableTeams(ctx: ModeLobbyContext) =
        policy.teams

    override fun spawnLocation(ctx: ModePlayerContext): Location {
        val arena = ctx.game().arena()
        val data = ctx.session()
        val team = data?.let {
            val others = match.session.players().asSequence()
                    .filterNot { id -> id == it.playerId() }
                    .mapNotNull { id -> Bukkit.getPlayer(id) }
                    .filter { player -> player.isOnline }
                    .map { player -> match.runtime.sessionStore().get(player)?.selectedTeam() }
            val assigned = policy.assign(
                it.selectedTeam(),
                it.getOrDefault(participant, false),
                others
            )
            it.selectedTeam(assigned)
            assigned.number().asInt
        }
        val points = team
                ?.let { arena.spawnGroup("team-$it") }
                .orEmpty()
                .ifEmpty { arena.spawnGroup("default") }
        if (points.isEmpty()) return arena.anchor()

        val players = Bukkit.getOnlinePlayers()
                .filter { it.isOnline }
                .map { it.location.point() }
        return points[policy.spawn(points.map { it.point() }, players)].clone()
    }

    private fun Location.point() =
        Point(requireNotNull(world).uid, x, y, z)

    override fun onEnterGame(ctx: ModePlayerContext) {
        val player = ctx.player()
        ctx.session()?.set(participant, true)
        player.gameMode = GameMode.ADVENTURE
        AttributeUtils.setBaseValue(player, 20.0, Attribute.MAX_HEALTH)
        player.health = (AttributeUtils.baseValue(player, Attribute.MAX_HEALTH) ?: 20.0)
                .coerceAtLeast(1.0)
        kit.apply(player, ctx.session())
        Msg.actionBar(
            player,
            Component.text("进入 battle 战场")
        )
    }

}
