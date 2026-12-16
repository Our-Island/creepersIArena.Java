package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.*
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors

class MiningRoundTest {

    private val ore = Ore(UUID.randomUUID(), 1, 2, 3)

    @Test
    fun competingClaimsExcludeEachOtherAndFinishWaitsForTheWinner() {
        val round = MiningRound(0)
        val players = List(2) { round.join(UUID.randomUUID(), true) }
        val start = CyclicBarrier(2)
        val results = Executors.newFixedThreadPool(2)
                .use { pool ->
                    players
                            .map { miner ->
                                pool.submit<MiningRound.Decision> {
                                    start.await()
                                    round.claim(miner, ore)
                                }
                            }
                            .map { it.get() }
                }

        val winner = results.filterIsInstance<MiningRound.Claim>().single()
        assertTrue(MiningRound.Ineligible in results)
        round.leave(players.first().player)
        assertFalse(round.finish())
        assertSame(
            MiningRound.Ineligible,
            round.claim(players.last(), ore.copy(x = 2))
        )
        winner.close()
        assertTrue(round.finish())
        assertEquals(1, round.score)
    }

    @Test
    fun interruptedWorldWriteCannotAwardTheSameOreTwice() {
        val round = MiningRound(0)
        val miner = round.join(UUID.randomUUID(), true)
        val claim = round.claim(miner, ore) as MiningRound.Claim
        claim.use { it.failed() }

        assertSame(MiningRound.Ineligible, round.claim(miner, ore))
        assertEquals(1, round.score)
        assertTrue(round.finish())
    }

    @Test
    fun phaseEndAndDisconnectRaceCommitAtMostOnce() {
        Executors.newFixedThreadPool(3).use { pool ->
            repeat(50) {
                val round = MiningRound(1)
                val miner = round.join(UUID.randomUUID(), true)
                val start = CyclicBarrier(3)
                val attempt = pool.submit<MiningRound.Decision> {
                    start.await()
                    round.claim(miner, ore)
                }
                val end = pool.submit<Boolean> {
                    start.await()
                    round.finish()
                }
                val leave = pool.submit {
                    start.await()
                    round.leave(miner.player)
                }

                val claim = attempt.get() as? MiningRound.Claim
                leave.get()
                assertEquals(claim == null, end.get())
                claim?.close()
                assertTrue(round.finish())
                assertEquals(if (claim == null) 0 else 1, round.score)
                assertSame(MiningRound.Ineligible, round.claim(miner, ore))
            }
        }
    }

    @Test
    fun disconnectAndPhaseReplacementInvalidateCapturedMiners() {
        val round = MiningRound(2)
        val miner = round.join(UUID.randomUUID(), true)
        round.leave(miner.player)
        val defender = round.join(miner.player, false)

        assertSame(MiningRound.Ineligible, round.claim(miner, ore))
        assertSame(MiningRound.Defending, round.claim(defender, ore))
        val next = MiningRound(2)
        next.join(miner.player, true)
        assertSame(MiningRound.Ineligible, next.claim(miner, ore))
        assertEquals(0, round.score)
        assertEquals(0, next.score)
    }

}
