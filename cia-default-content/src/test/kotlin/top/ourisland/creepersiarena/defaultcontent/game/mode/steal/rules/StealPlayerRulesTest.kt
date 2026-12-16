package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.api.ability.AbilityDecision.ALLOW
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CHOOSE_JOB_PHASE
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SPECTATOR_TOUR
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam.BLUE
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam.RED
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.AbilityRule
import top.ourisland.creepersiarena.game.api.player.PlayerModeConfig
import top.ourisland.creepersiarena.game.api.player.PlayerSettings
import top.ourisland.creepersiarena.game.api.player.Point
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.player.*
import java.util.*
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest

class StealPlayerRulesTest {

    @Test
    fun tourIncludesSpectatorsAndVictoryWaitsForOutstandingOreWrites(): TestResult =
        runTest {
            val mode = GameModeId(ContentId(Namespace("cia"), "steal"))
            val config = StealModeConfig(
                minPlayerToStart = 2,
                dynamicReadyRequirement = false,
                startCountdownSeconds = 1,
                spectatorTourSeconds = 1,
                chooseJobSeconds = 1,
                totalRound = 1,
                timePerRoundSeconds = 10,
                targetMineCount = 1,
                scoreToWin = 1,
                roundCelebrationSeconds = 1,
                gameEndCelebrationSeconds = 1,
                mineCooldownSeconds = 3,
                allowLobbyJobSelection = false,
                allowRespawnJobSelection = false
            )
            val point = Point(UUID.randomUUID(), 0.0, 64.0, 0.0)
            val settings = PlayerSettings(
                point,
                point,
                point,
                0,
                1,
                emptyList(),
                mapOf(
                    STEAL_SPECTATOR_TOUR to AbilityRule(ALLOW, listOf("SPECTATOR_TOUR")),
                    STEAL_CHOOSE_JOB_PHASE to AbilityRule(ALLOW, listOf("CHOOSE_JOB")),
                ),
            )
            val connections = PlayerLifecycleManager()
            val registry = GameDefinitionRegistry().apply {
                register(SessionPlayerModes(connections).define(mode) {
                    PlayerModeConfig(
                        settings, StealPlayerRules(
                            config,
                            point,
                            emptyMap(),
                            1,
                            0
                        )
                    )
                })
            }
            val manager = GameSessionManager(
                this,
                registry,
                { listOf(ArenaId("hall")) },
                { _, _ -> null },
                NOP_LOGGER
            )
            val coordinator = GameCoordinator(connections, manager) {}
            val red = PlayerId(UUID.randomUUID())
            val blue = PlayerId(UUID.randomUUID())
            val observer = PlayerId(UUID.randomUUID())
            try {
                val session = coordinator.start(mode)
                fun roster() =
                    session.snapshot() as RosterSnapshot<*>

                fun member(player: PlayerId) =
                    roster().members.getValue(player)

                fun match() =
                    (roster().mode as StealSessionState).match

                suspend fun act(player: PlayerId, action: PlayerAction) {
                    val receipt = session.send(PlayerInput(member(player), action))
                    assertEquals(Outcome.ACCEPTED, receipt.outcome)
                }

                suspend fun step(frame: MiningRound.Frame? = null) {
                    assertEquals(
                        Outcome.ACCEPTED,
                        session.send(LogicalStep(frame)).outcome
                    )
                }

                coordinator.login(observer)
                for ((player, team) in listOf(red to RED, blue to BLUE)) {
                    coordinator.login(player)
                    act(player, PlayerAction.SelectTeam(team.id))
                    act(player, PlayerAction.Join(JoinSource.HUB_REQUEST))
                }
                step()
                assertTrue(match().stage is Stage.Countdown)
                val oldClick = PlayerInput(member(blue), PlayerAction.ToggleReady)
                act(blue, PlayerAction.ToggleReady)
                assertNull(member(blue).participation)
                assertEquals(Outcome.REJECTED, session.send(oldClick).outcome)
                step()
                assertTrue(match().stage is Stage.Lobby)
                act(blue, PlayerAction.ToggleReady)
                assertEquals(BLUE.id, member(blue).team)
                step()
                step()
                assertTrue(match().stage is Stage.Tour)
                val lateClick = PlayerInput(member(blue), PlayerAction.ToggleReady)
                assertEquals(Outcome.REJECTED, session.send(lateClick).outcome)
                assertTrue(roster().members.values.all { it.state == PlayerState.SPECTATE })
                step()
                assertTrue(match().stage is Stage.Selection)
                assertEquals(PlayerState.SPECTATE, member(observer).state)
                assertEquals(PlayerState.IN_GAME, member(red).state)
                assertEquals(BLUE.id, member(blue).team)
                step()
                assertTrue(match().stage is Stage.Playing)
                assertEquals(Outcome.REJECTED, session.send(LogicalStep()).outcome)

                val playing = roster()
                val mining = StealMining(playing.session(), 1)
                val round = requireNotNull(mining.round(roster()))
                val miner = round.miner(blue.value)
                val claim = round.claim(miner, Ore(point.world, 1, 2, 3)) as MiningRound.Claim
                claim.use {
                    act(red, PlayerAction.Death())
                    step(mining.advance(roster()))
                    assertTrue(match().stage is Stage.Playing)
                }
                val frame = mining.advance(roster())
                val late = session.prepare(LogicalStep(frame))
                step(frame)
                assertEquals(BLUE, (match().stage as Stage.Final).winner)
                assertEquals(Outcome.STALE, session.send(late).outcome)
                step()
                assertTrue(match().waiting)
                assertNull(mining.round(roster()))
                assertNull(mining.round(playing))
                mining.close()
                assertNull(mining.advance(playing))
                assertSame(
                    MiningRound.Ineligible,
                    round.claim(miner, Ore(point.world, 4, 5, 6))
                )
                assertTrue(roster().members.values.all {
                    it.state == PlayerState.HUB && it.participation == null && it.team == null
                })
            } finally {
                coordinator.close()
            }
        }

}
