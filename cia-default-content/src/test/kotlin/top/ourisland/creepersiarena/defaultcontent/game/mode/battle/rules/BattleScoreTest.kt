package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.api.ability.AbilityDecision
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_PROGRESS_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.AbilityRule
import top.ourisland.creepersiarena.game.api.player.PlayerModeConfig
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.game.api.player.Point
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.player.*
import java.util.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestResult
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

    @Test
    fun killUsesCurrentRosterAndBothParticipationGenerations(): TestResult =
        runTest {
            val killer = PlayerId(UUID.randomUUID())
            val victim = PlayerId(UUID.randomUUID())
            val third = PlayerId(UUID.randomUUID())
            val mode = GameModeId(ContentId(Namespace("cia"), "battle"))
            val anchor = Point(UUID.randomUUID(), 0.0, 64.0, 0.0)
            val settings = PlayerSettings(
                anchor, anchor, anchor, 0, 1, emptyList(),
                mapOf(
                    CoreAbilities.RESPAWN_COUNTDOWN to AbilityRule(AbilityDecision.ALLOW),
                    BATTLE_PROGRESS_FEEDBACK to AbilityRule(AbilityDecision.ALLOW, setOf("BATTLE")),
                ),
            )
            val connections = PlayerLifecycleManager()
            val registry = GameDefinitionRegistry().apply {
                register(SessionPlayerModes(connections).define(mode) {
                    PlayerModeConfig(settings, BattleRules(config, emptyMap()))
                })
            }
            val feedback = mutableListOf<BattleProgress>()
            val deliver = CompletableDeferred<Unit>()
            val manager = GameSessionManager(
                this,
                registry,
                { listOf(ArenaId("test")) },
                { _, effect ->
                    if (effect is BattleProgress) {
                        deliver.await()
                        feedback += effect
                    }
                    null
                },
                NOP_LOGGER,
            )
            val coordinator = GameCoordinator(connections, manager) {}
            try {
                val session = coordinator.start(mode)
                fun roster() = session.snapshot() as RosterSnapshot<*>
                fun member(id: PlayerId) = roster().members.getValue(id)
                fun score() = (roster().mode as BattleState).score
                fun token(id: PlayerId) = requireNotNull(member(id).participation)

                suspend fun act(player: PlayerId, action: PlayerAction) {
                    val receipt = session.send(PlayerInput(member(player), action))
                    assertEquals(Outcome.ACCEPTED, receipt.outcome)
                }

                suspend fun join(player: PlayerId, team: TeamId?) {
                    coordinator.login(player)
                    if (team != null) act(player, PlayerAction.SelectTeam(team))
                    act(player, PlayerAction.Join(JoinSource.HUB_REQUEST))
                }

                join(killer, null)
                join(victim, null)
                join(third, red)
                assertEquals(red, member(killer).team)
                assertEquals(blue, member(victim).team)
                val attacker = token(killer)
                val target = token(victim)
                val before = score()
                act(victim, PlayerAction.Damage(attacker, false))
                val death = PlayerInput(member(victim), PlayerAction.Death())
                val kill = session.prepare(death, target)
                val late = session.prepare(death, target)
                assertEquals(Outcome.ACCEPTED, session.send(kill).outcome)
                assertEquals(Outcome.DUPLICATE, session.send(kill).outcome)
                assertEquals(0, before.killsFor(1))
                assertEquals(1, score().killsFor(1))
                assertEquals(75, score().progress)

                act(third, PlayerAction.Death(attacker))
                assertEquals(75, score().progress)
                coordinator.disconnect(member(third).connection, Departure.QUIT)
                coordinator.disconnect(member(victim).connection, Departure.QUIT)
                join(victim, blue)
                assertEquals(Outcome.STALE, session.send(late).outcome)
                act(victim, PlayerAction.Death(attacker))
                assertEquals(2, score().killsFor(1))
                assertEquals(175, score().progress)
                deliver.complete(Unit)
                testScheduler.runCurrent()
                assertEquals(
                    listOf(
                        BattleProgress(attacker, 75, config.mapProgressTarget),
                        BattleProgress(attacker, 175, config.mapProgressTarget),
                    ),
                    feedback,
                )

                act(victim, PlayerAction.ObservedRespawn)
                repeat(config.respawnTimeSeconds) { session.send(LogicalStep()) }
                assertEquals(blue, member(victim).team)
                assertEquals(PlayerState.IN_GAME, member(victim).state)
                coordinator.disconnect(member(killer).connection, Departure.QUIT)
                join(killer, red)
                act(victim, PlayerAction.Death(attacker))
                assertEquals(175, score().progress)
            } finally {
                coordinator.close()
            }
            assertEquals(2, feedback.size)
        }

}
