package top.ourisland.creepersiarena.defaultcontent.game.mode.battle;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.mode.GameModeId;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.player.PlayerSession;
import top.ourisland.creepersiarena.api.game.player.PlayerState;
import top.ourisland.creepersiarena.api.identity.ExtensionSessionData;
import top.ourisland.creepersiarena.api.identity.SessionDataKey;
import top.ourisland.creepersiarena.defaultcontent.DefaultContentRuntimeIdentity;
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds;
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig;

import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jspecify.annotations.NonNull;

public final class BattleState {

    static final GameModeId TYPE = DefaultModeIds.BATTLE;
    private static final ExtensionSessionData SESSION_DATA = DefaultContentRuntimeIdentity.sessionData();
    static final SessionDataKey<Boolean> PARTICIPANT_KEY = SESSION_DATA.key(
            "battle/participant",
            Boolean.class
    );

    @Getter private final GameRuntime runtime;
    @Getter private final GameSession session;
    @Getter private final BattleModeConfig config;

    private BattleScore score = new BattleScore();
    @Getter private boolean rotationPending;
    @Getter private boolean mapTargetReachedAnnounced;

    public BattleState(
            GameRuntime runtime,
            GameSession session,
            BattleModeConfig config
    ) {
        this.runtime = runtime;
        this.session = session;
        this.config = config;
    }

    static boolean markedFighter(PlayerSession player) {
        return player != null && player.getOrDefault(PARTICIPANT_KEY, false);
    }

    public float progressRatio() {
        return Math.clamp((float) mapProgress() / config.mapProgressTarget(), 0.0F, 1.0F);
    }

    public int mapProgress() {
        return score.getProgress();
    }

    public void rotationPending(boolean rotationPending) {
        this.rotationPending = rotationPending;
    }

    public void mapTargetReachedAnnounced(boolean mapTargetReachedAnnounced) {
        this.mapTargetReachedAnnounced = mapTargetReachedAnnounced;
    }

    public void markFighter(PlayerSession player) {
        if (player == null) {
            return;
        }
        player.set(PARTICIPANT_KEY, true);
    }

    public void clearFighter(PlayerSession player) {
        if (player == null) {
            return;
        }
        player.remove(PARTICIPANT_KEY);
    }

    public Set<UUID> players() {
        return session.players();
    }

    public boolean recordKill(Player killer, Player victim) {
        if (killer == null || victim == null || killer.equals(victim)) {
            return false;
        }
        if (!isFighter(killer) || !isFighter(victim)) {
            return false;
        }

        var killerSession = runtime.sessionStore().get(killer);
        var victimSession = runtime.sessionStore().get(victim);
        var team = BattleScore.creditedTeam(
                killerSession == null
                        ? null
                        : killerSession.selectedTeam(),
                victimSession == null
                        ? null
                        : victimSession.selectedTeam(),
                config.maxTeam()
        );
        if (team == null) {
            return false;
        }

        int points = config.killProgressForPopulation(onlineFighterCount());
        score = score.recordKill(team, points, config.mapProgressTarget());
        return true;
    }

    public boolean isFighter(Player player) {
        if (player == null || !player.isOnline()) {
            return false;
        }
        if (!session.players().contains(player.getUniqueId())) {
            return false;
        }
        var playerSession = runtime.sessionStore().get(player);
        return playerSession != null && playerSession.state() == PlayerState.IN_GAME;
    }

    public int onlineFighterCount() {
        return (int) session.players().stream()
                .map(Bukkit::getPlayer)
                .filter(this::isFighter)
                .count();
    }

    public boolean reachedMapTarget() {
        return mapProgress() >= config.mapProgressTarget();
    }

    public Component mapRotationDisabledMessage() {
        return Component.text(
                        "Battle map progress target reached, but automatic rotation is disabled: ",
                        NamedTextColor.YELLOW
                )
                .append(Component.text(session.arena().id().value(), NamedTextColor.GOLD))
                .append(Component.text(" | ", NamedTextColor.DARK_GRAY))
                .append(scoreSummaryComponent());
    }

    public Component scoreSummaryComponent() {
        var out = Component.empty();
        var first = true;
        for (int team = 1; team <= config.maxTeam(); team++) {
            int kills = score.killsFor(team);
            if (kills <= 0) {
                continue;
            }
            if (!first) {
                out = out.append(Component.text(" / ", NamedTextColor.GRAY));
            }
            out = out.append(Component.text("Team " + team + " ", NamedTextColor.GRAY))
                    .append(Component.text(kills, NamedTextColor.WHITE));
            first = false;
        }
        return first
                ? Component.text("no kills recorded", NamedTextColor.GRAY)
                : out;
    }

    public @NonNull Component mapFinishedMessage() {
        return Component.text("Battle map complete: ", NamedTextColor.GOLD)
                .append(Component.text(session.arena().id().value(), NamedTextColor.YELLOW))
                .append(Component.text(" | ", NamedTextColor.DARK_GRAY))
                .append(scoreSummaryComponent());
    }

    public @NonNull String scoreSummary() {
        var out = new StringBuilder();
        var first = true;
        for (int team = 1; team <= config.maxTeam(); team++) {
            int kills = score.killsFor(team);
            if (kills <= 0) {
                continue;
            }
            if (!first) {
                out.append(" / ");
            }
            out.append("Team ").append(team).append(" ").append(kills);
            first = false;
        }
        return first
                ? "no kills recorded"
                : out.toString();
    }

}
