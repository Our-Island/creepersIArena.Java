package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime;

import org.junit.jupiter.api.Test;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.Ore;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StealStateTest {

    @Test
    void tracksParticipantsTeamsAliveAndCooldownsWithoutBukkitRuntime() {
        var state = state();
        var red = UUID.randomUUID();
        var blue = UUID.randomUUID();

        state.participants.add(red);
        state.participants.add(blue);
        state.alive.add(red);
        state.alive.add(blue);
        state.setTeam(red, StealTeam.RED);
        state.setTeam(blue, StealTeam.BLUE);
        state.beginMining();
        var round = state.mining;
        var miner = round.miner(blue);
        var ore = new Ore(UUID.randomUUID(), 1, 2, 3);
        assertInstanceOf(MiningRound.Claim.class, round.claim(miner, ore)).close();

        assertTrue(state.isParticipant(red));
        assertEquals(1, state.participantsOn(StealTeam.RED));
        assertEquals(1, state.livingOn(StealTeam.BLUE));
        for (int seconds = state.modeConfig().mineCooldownSeconds(); seconds > 0; seconds--) {
            var cooling = assertInstanceOf(MiningRound.Cooling.class, round.claim(miner, ore));
            assertEquals(seconds, cooling.getSeconds());
            round.tick();
        }
        assertInstanceOf(MiningRound.Claim.class, round.claim(miner, ore)).close();

        state.markDead(red);
        assertFalse(state.isAlive(red));
        assertEquals(0, state.livingOn(StealTeam.RED));
    }

    private StealState state() {
        return new StealState(
                new StealModeConfig(2, true, 15, 11, 10, 7, 180, 10, 4, 5, 10, 3, false, false),
                new StealArenaConfig(List.of(), List.of(), List.of(), null)
        );
    }

    @Test
    void wholeGameResetClearsModeOwnedRuntimeCollections() {
        var state = state();
        var player = UUID.randomUUID();

        state.phase = StealPhase.ROUND_PLAYING;
        state.remainingSeconds = 99;
        state.roundIndex = 3;
        state.redWins = 2;
        state.blueWins = 1;
        state.targetMineCount = 3;
        state.participants.add(player);
        state.alive.add(player);
        state.setTeam(player, StealTeam.BLUE);
        state.beginMining();
        var miner = state.mining.miner(player);
        var ore = new Ore(UUID.randomUUID(), 1, 2, 3);
        assertInstanceOf(MiningRound.Claim.class, state.mining.claim(miner, ore)).close();

        state.resetWholeGame();

        assertEquals(StealPhase.LOBBY, state.phase);
        assertEquals(0, state.remainingSeconds);
        assertEquals(0, state.roundIndex);
        assertEquals(0, state.redWins);
        assertEquals(0, state.blueWins);
        assertEquals(0, state.mining.getScore());
        assertEquals(10, state.targetMineCount);
        assertTrue(state.participants.isEmpty());
        assertTrue(state.alive.isEmpty());
        assertTrue(state.teams.isEmpty());
        assertNull(state.mining.miner(player));
    }

}
