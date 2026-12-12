package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import java.util.*
import kotlinx.coroutines.test.runTest

class BattleScoreTest {

    private val config = BattleModeConfig.from(null)
    private val red = TeamId.numbered(1)
    private val blue = TeamId.numbered(2)

    @Test
    fun comparesTeamIdentityBeforeNormalizingTheScoreBucket() {
        assertNull(
            BattleScore.creditedTeam(
                red,
                red,
                4
            )
        )
        assertEquals(
            1,
            BattleScore.creditedTeam(
                red,
                blue,
                4
            )
        )
        assertEquals(
            0,
            BattleScore.creditedTeam(
                null,
                null,
                4
            )
        )
        assertEquals(
            1,
            BattleScore.creditedTeam(
                TeamId("other"),
                red,
                4
            )
        )
        assertEquals(
            4,
            BattleScore.creditedTeam(
                TeamId.numbered(9),
                TeamId.numbered(4),
                4
            )
        )
    }

    @Test
    fun preservesPopulationBoundariesAndCapsProgressWithoutFreezingKills() {
        val points = listOf(100, 100, 75, 75, 60, 60, 60, 45, 45, 45, 30, 30, 30, 30, 20)
        val initial = BattleScore()

        points.forEachIndexed { index, expected ->
            val delta = config.killProgressForPopulation(index + 1)
            assertEquals(
                expected,
                initial.recordKill(1, delta, 4000).progress
            )
        }

        val capped = initial.recordKill(1, 100, 50)
        val next = capped.recordKill(1, 100, 50)

        assertEquals(0, initial.killsFor(1))
        assertEquals(1, capped.killsFor(1))
        assertEquals(2, next.killsFor(1))
        assertEquals(50, next.progress)
    }

    private fun fighter() =
        Participation(PlayerId(UUID.randomUUID()), UUID.randomUUID(), UUID.randomUUID())

    @Test
    fun killUsesCurrentRosterAndBothParticipationGenerations() = runTest {
        val killer = fighter()
        val victim = fighter()
        val third = fighter()
        val mode = object : GameModeDefinition<BattleScoring.State> {

            override fun id() =
                GameModeId(ContentId(Namespace("cia"), "battle"))

            override fun createSession(context: Creation) =
                BattleScoring(context.session, config)

        }
        val registry = GameDefinitionRegistry().apply { register(mode) }
        val manager = GameSessionManager(
            this,
            registry,
            { listOf(ArenaId("test")) },
            { _, _ -> null },
            NOP_LOGGER
        )

        try {
            val session = manager.start(mode.id())
            session.send(BattleScoring.Join(killer, red))
            session.send(BattleScoring.Join(victim, blue))
            session.send(BattleScoring.Join(third, red))
            val before = session.snapshot() as BattleScoring.View
            val kill = session.prepare(BattleScoring.Kill(victim), killer)
            val late = session.prepare(BattleScoring.Kill(victim), killer)

            assertEquals(Receipt(Outcome.ACCEPTED, 4), session.send(kill))
            assertEquals(Receipt(Outcome.DUPLICATE, 4), session.send(kill))
            assertEquals(Outcome.REJECTED, session.send(BattleScoring.Kill(third), killer).outcome)
            assertEquals(Outcome.REJECTED, session.send(BattleScoring.Kill(killer), killer).outcome)
            val after = session.snapshot() as BattleScoring.View
            assertEquals(0, before.score.killsFor(1))
            assertEquals(1, after.score.killsFor(1))
            assertEquals(75, after.score.progress)

            session.send(BattleScoring.Leave, victim)
            session.send(BattleScoring.Leave, third)
            val replacement = victim.copy(generation = UUID.randomUUID())
            session.send(BattleScoring.Join(replacement, blue))
            assertEquals(Outcome.REJECTED, session.send(late).outcome)
            val current = BattleScoring.Kill(replacement)
            assertEquals(Outcome.ACCEPTED, session.send(current, killer).outcome)
            session.send(BattleScoring.Leave, killer)
            assertEquals(Outcome.STALE, session.send(current, killer).outcome)
            val final = session.snapshot() as BattleScoring.View
            assertEquals(2, final.score.killsFor(1))
            assertEquals(175, final.score.progress)
        } finally {
            manager.close()
        }
    }

}
