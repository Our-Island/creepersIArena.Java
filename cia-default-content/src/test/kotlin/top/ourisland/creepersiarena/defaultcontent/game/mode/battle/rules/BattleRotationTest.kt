package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.slf4j.helpers.NOPLogger.NOP_LOGGER
import top.ourisland.creepersiarena.api.ability.AbilityDecision.ALLOW
import top.ourisland.creepersiarena.api.ability.CoreAbilities.RESPAWN_COUNTDOWN
import top.ourisland.creepersiarena.api.game.mode.context.JoinSource.HUB_REQUEST
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_MAP_PROGRESS_ROTATION
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds.BATTLE
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.*
import top.ourisland.creepersiarena.game.runtime.GameDefinitionRegistry
import top.ourisland.creepersiarena.game.runtime.GameSessionManager
import top.ourisland.creepersiarena.game.runtime.SessionHooks
import top.ourisland.creepersiarena.game.runtime.player.*
import java.util.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest

class BattleRotationTest {

    @Test
    fun replacementStartsAfterBothHubTransfersAndOldSessionCleanup(): TestResult =
        rotation(respawned = true)

    @Test
    fun deathScreenDefersOnlyTheVictimsTransferIntoTheReplacement(): TestResult =
        rotation(respawned = false)

    private fun rotation(respawned: Boolean) =
        runTest {
            val events = mutableListOf<String>()
            val returning = CompletableDeferred<Unit>()
            val returned = CompletableDeferred<Unit>()
            val connections = PlayerLifecycleManager()
            val point = Point(UUID.randomUUID(), 0.0, 64.0, 0.0)
            val settings = PlayerSettings(
                point, point, point, 0, 1, emptyList(),
                mapOf(
                    BATTLE_MAP_PROGRESS_ROTATION to AbilityRule(ALLOW),
                    RESPAWN_COUNTDOWN to AbilityRule(ALLOW),
                ),
            )
            val config = BattleModeConfig(
                singleGameTimeSeconds = 600,
                respawnTimeSeconds = 8,
                maxTeam = 2,
                teamAutoBalancing = true,
                forceBalancing = true,
                mapProgressTarget = 100,
                entranceEnabled = true,
                killProgress = null
            )
            val registry = GameDefinitionRegistry().apply {
                register(SessionPlayerModes(connections).define(BATTLE) {
                    events += "start ${it.arena}"
                    PlayerModeConfig(settings, BattleRules(config, emptyMap()))
                })
            }
            val manager = GameSessionManager(
                this,
                registry,
                { listOf(ArenaId("first"), ArenaId("second")) },
                { _, effect ->
                    when (effect) {
                        is BattleDisplay if effect.action == BattleEffect.Result -> {
                            assertEquals(ArenaId("first"), effect.arena)
                            assertEquals(2, effect.audience.size)
                            assertEquals(100, effect.score.progress)
                            events += "result"
                        }

                        is PlayerEffect if effect.presentation is Presentation.Transfer &&
                                "result" in events -> {
                            returning.complete(Unit)
                            returned.await()
                            events += "hub"
                        }
                    }
                    null
                },
                NOP_LOGGER,
                object : SessionHooks {
                    override suspend fun ending(
                        context: Creation,
                        last: GameSnapshot,
                        reason: String,
                        failure: Throwable?,
                    ) {
                        assertTrue((last as RosterSnapshot<*>).players().isEmpty())
                        events += "end ${context.arena}"
                    }
                },
            )
            val coordinator = GameCoordinator(connections, manager) {}
            try {
                val first = coordinator.start(BATTLE)
                fun member(id: PlayerId) =
                    (first.snapshot() as RosterSnapshot<*>).members.getValue(id)

                suspend fun join(): Member {
                    val id = PlayerId(UUID.randomUUID())
                    coordinator.login(id)
                    val join = PlayerInput(member(id), PlayerAction.Join(HUB_REQUEST))
                    assertEquals(Outcome.ACCEPTED, first.send(join).outcome)
                    return member(id)
                }

                val killer = join()
                val victim = join()
                val death = PlayerInput(victim, PlayerAction.Death(killer.participation))
                assertEquals(Outcome.ACCEPTED, first.send(death).outcome)
                if (respawned) {
                    val input = PlayerInput(victim, PlayerAction.ObservedRespawn)
                    assertEquals(Outcome.ACCEPTED, first.send(input).outcome)
                }
                assertEquals(Outcome.ACCEPTED, first.send(LogicalStep()).outcome)
                returning.await()
                assertSame(first, manager.active())
                assertEquals(Outcome.STALE, first.send(LogicalStep()).outcome)
                returned.complete(Unit)
                testScheduler.advanceUntilIdle()
                val transfers = if (respawned) listOf("hub", "hub") else listOf("hub")
                val order = buildList {
                    addAll(listOf("start first", "result"))
                    addAll(transfers)
                    addAll(listOf("end first", "start second"))
                }
                assertEquals(order, events)
                val next = requireNotNull(manager.active())
                val roster = next.snapshot() as RosterSnapshot<*>
                assertEquals(2, roster.members.size)
                assertTrue(roster.members.values.all { it.state == PlayerState.HUB })
                assertEquals(Outcome.CLOSED, first.send(death).outcome)
                val pending = roster.members.getValue(victim.connection.player)
                assertEquals(!respawned, pending.dead)
                if (!respawned) {
                    assertEquals(Destination.Hub, roster.respawnPlan(pending).destination)
                    val resume = PlayerInput(pending, PlayerAction.ObservedRespawn)
                    assertEquals(Outcome.ACCEPTED, next.send(resume).outcome)
                    assertEquals(Outcome.REJECTED, next.send(resume).outcome)
                    testScheduler.advanceUntilIdle()
                    assertEquals(order + "hub", events)
                }
            } finally {
                coordinator.close()
            }
        }

}
