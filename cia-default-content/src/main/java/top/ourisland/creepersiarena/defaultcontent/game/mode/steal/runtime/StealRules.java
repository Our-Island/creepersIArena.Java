package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.flow.decision.JoinDecision;
import top.ourisland.creepersiarena.api.game.flow.decision.RespawnDecision;
import top.ourisland.creepersiarena.api.game.mode.GameModeId;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.mode.IModeRules;
import top.ourisland.creepersiarena.api.game.mode.context.JoinContext;
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource;
import top.ourisland.creepersiarena.api.game.mode.context.LeaveContext;
import top.ourisland.creepersiarena.api.game.mode.context.RespawnContext;
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds;
import top.ourisland.creepersiarena.paper.api.Msg;

final class StealRules implements IModeRules {

    private final GameRuntime runtime;
    private final GameSession game;
    private final StealMatch match;

    StealRules(
            GameRuntime runtime,
            GameSession game,
            StealMatch match
    ) {
        this.runtime = runtime;
        this.game = game;
        this.match = match;
    }

    @Override
    public GameModeId type() {
        return DefaultModeIds.STEAL;
    }

    @Override
    public JoinDecision onJoin(JoinContext ctx) {
        return switch (match.getState().getPhase()) {
            case LOBBY, START_COUNTDOWN -> ctx.source() == JoinSource.HUB_REQUEST
                    ? joinAsReady(ctx)
                    : attachWaitingAudience(ctx);
            case SPECTATOR_TOUR,
                 CHOOSE_JOB,
                 ROUND_PLAYING,
                 ROUND_CELEBRATION,
                 GAME_END_CELEBRATION -> {
                var view = match.getArena().spectatorFallbackOrAnchor(game.arena());
                yield new JoinDecision.ToSpectate(view);
            }
        };
    }

    private JoinDecision joinAsReady(JoinContext ctx) {
        StealPlayerState.ready(ctx.session(), true);
        StealPlayerState.participant(ctx.session(), false);
        StealPlayerState.alive(ctx.session(), false);

        ctx.player()
                .playSound(
                        ctx.player(),
                        Sound.BLOCK_NOTE_BLOCK_PLING,
                        SoundCategory.PLAYERS,
                        1.0f,
                        2.0f
                );
        Msg.actionBar(
                ctx.player(),
                Component.text("✪ 你已准备加入偷窃模式，不会立即传送", NamedTextColor.GREEN)
        );
        return new JoinDecision.AttachToHub();
    }

    private JoinDecision attachWaitingAudience(JoinContext ctx) {
        StealPlayerState.ready(ctx.session(), false);
        StealPlayerState.participant(ctx.session(), false);
        StealPlayerState.alive(ctx.session(), false);
        return new JoinDecision.ToHub();
    }

    @Override
    public void onLeave(LeaveContext ctx) {
        StealPlayerState.clear(ctx.session());
        match.leave(ctx.player().getUniqueId());
    }

    @Override
    public RespawnDecision onRespawn(RespawnContext ctx) {
        var teammateView = livingTeammateLocation(ctx);
        if (teammateView != null) {
            return new RespawnDecision.Spectate(teammateView);
        }

        return new RespawnDecision.Spectate(match.getArena()
                .spectatorFallbackOrAnchor(game.arena()));
    }

    private Location livingTeammateLocation(RespawnContext ctx) {
        if (ctx == null || ctx.player() == null) {
            return null;
        }

        var victimId = ctx.player().getUniqueId();
        var team = match.team(victimId);
        if (team == null) {
            return null;
        }

        return match.participantIds().stream()
                .filter(candidateId -> candidateId != null && !candidateId.equals(victimId))
                .filter(candidateId -> match.isAlive(candidateId)
                        && match.team(candidateId) == team)
                .map(Bukkit::getPlayer)
                .filter(teammate -> teammate != null && teammate.isOnline())
                .findFirst()
                .map(teammate -> teammate.getLocation().clone())
                .orElse(null);
    }

}
