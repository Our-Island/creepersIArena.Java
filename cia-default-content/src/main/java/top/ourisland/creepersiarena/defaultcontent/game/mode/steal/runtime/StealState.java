package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime;

import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound;

import java.util.*;

final class StealState {

    final StealBossBars bossBars = new StealBossBars();
    final Set<UUID> participants = new LinkedHashSet<>();
    final Set<UUID> alive = new LinkedHashSet<>();
    final Map<UUID, StealTeam> teams = new LinkedHashMap<>();
    volatile MiningRound mining;
    private final StealModeConfig modeConfig;
    private final StealArenaConfig arenaConfig;
    StealPhase phase = StealPhase.LOBBY;
    int remainingSeconds;
    int roundIndex;
    int redWins;
    int blueWins;
    int targetMineCount = 10;
    int tourStep = -1;
    boolean closing;

    StealState(StealModeConfig modeConfig, StealArenaConfig arenaConfig) {
        this.modeConfig = Objects.requireNonNull(modeConfig, "modeConfig");
        mining = new MiningRound(modeConfig.mineCooldownSeconds());
        this.arenaConfig = Objects.requireNonNull(arenaConfig, "arenaConfig");
        this.targetMineCount = Math.max(1, modeConfig.targetMineCount());
    }

    StealModeConfig modeConfig() {
        return modeConfig;
    }

    StealArenaConfig arenaConfig() {
        return arenaConfig;
    }

    void resetWholeGame() {
        phase = StealPhase.LOBBY;
        remainingSeconds = 0;
        roundIndex = 0;
        redWins = 0;
        blueWins = 0;
        resetMining();
        targetMineCount = Math.max(1, modeConfig.targetMineCount());
        tourStep = -1;
        closing = false;
        participants.clear();
        alive.clear();
        teams.clear();
    }

    void resetRoundCounters(int targetMineCount) {
        resetMining();
        this.targetMineCount = Math.max(1, targetMineCount);
        alive.clear();
        alive.addAll(participants);
    }

    boolean isParticipant(UUID id) {
        return id != null && participants.contains(id);
    }

    boolean isAlive(UUID id) {
        return id != null && alive.contains(id);
    }

    void markDead(UUID id) {
        if (id == null) return;
        mining.leave(id);
        alive.remove(id);
    }

    void removeParticipant(UUID id) {
        if (id == null) return;
        participants.remove(id);
        alive.remove(id);
        teams.remove(id);
        mining.leave(id);
    }

    void setTeam(UUID id, StealTeam team) {
        if (id == null || team == null) return;
        teams.put(id, team);
    }

    StealTeam team(UUID id) {
        return id == null ? null : teams.get(id);
    }

    int wins(StealTeam team) {
        return team == StealTeam.RED ? redWins : blueWins;
    }

    void addWin(StealTeam team) {
        if (team == StealTeam.RED) redWins++;
        if (team == StealTeam.BLUE) blueWins++;
    }

    int livingOn(StealTeam team) {
        int count = 0;
        for (UUID id : alive) {
            if (teams.get(id) == team) count++;
        }
        return count;
    }

    int participantsOn(StealTeam team) {
        int count = 0;
        for (UUID id : participants) {
            if (teams.get(id) == team) count++;
        }
        return count;
    }

    Set<UUID> participantIds() {
        return Collections.unmodifiableSet(participants);
    }

    void resetMining() {
        mining.finish();
        mining = new MiningRound(modeConfig.mineCooldownSeconds());
    }

    void beginMining() {
        var next = new MiningRound(modeConfig.mineCooldownSeconds());
        for (var player : alive) {
            if (isParticipant(player)) next.join(player, team(player) == StealTeam.BLUE);
        }
        mining.finish();
        mining = next;
    }

}
