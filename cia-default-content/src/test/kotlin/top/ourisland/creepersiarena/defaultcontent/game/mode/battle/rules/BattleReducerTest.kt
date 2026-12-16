package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleCommand.*
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleEffect.*
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.player.Point
import java.util.*
import kotlin.random.Random

class BattleReducerTest {

    private val config = BattleModeConfig(
        singleGameTimeSeconds = 600,
        respawnTimeSeconds = 8,
        maxTeam = 2,
        teamAutoBalancing = true,
        forceBalancing = true,
        mapProgressTarget = 100,
        entranceEnabled = true,
        killProgress = null
    )
    private val red = Fighter(UUID.randomUUID(), TeamId.numbered(1))
    private val blue = Fighter(UUID.randomUUID(), TeamId.numbered(2))
    private val reducer = BattleReducer(config)

    @Test
    fun feedbackAndRotationFollowTheRecordedOrder() {
        val initial = BattleState(ArenaId("first"))
        val tick = Tick(bar = true, rotate = true)
        assertEquals(listOf(ShowBar), reducer.reduce(initial, tick).effects)
        val credited = reducer.reduce(initial, Kill(red, blue, 2))
        assertEquals(listOf(Feedback(red.id, 100)), credited.effects)
        val paused = Tick(bar = false, rotate = false)
        val first = reducer.reduce(credited.state, paused)
        assertEquals(listOf(HideBar, Announce), first.effects)
        assertEquals(listOf(HideBar), reducer.reduce(first.state, paused).effects)
        val capped = reducer.reduce(first.state, Kill(red, blue, 2))
        assertEquals(listOf(Feedback(red.id, 100)), capped.effects)
        assertEquals(2, capped.state.score.killsFor(1))
        val finish = reducer.reduce(capped.state, tick)
        assertEquals(listOf(ShowBar, HideBar, Result, ReturnToHub, Rotate), finish.effects)
        assertTrue(reducer.reduce(finish.state, tick).effects.isEmpty())
        assertEquals(listOf(HideBar), reducer.reduce(finish.state, Stop).effects)
        assertFalse(initial.announced)
        assertFalse(credited.state.rotating)
    }

    @Test
    fun eligibilityUsesPresenceAndRealTeamIdentity() {
        val friendly = blue.copy(team = red.team)
        assertTrue(BattlePlayerPolicy.cancelDamage(red, friendly))
        assertTrue(BattlePlayerPolicy.cancelDamage(null, blue))
        assertTrue(BattlePlayerPolicy.cancelDamage(red, null))
        assertFalse(BattlePlayerPolicy.cancelDamage(null, null))
        assertFalse(BattlePlayerPolicy.cancelDamage(red, blue))
        listOf(null, red, friendly).forEach {
            assertFalse(
                reducer.reduce(
                    BattleState(ArenaId("first")),
                    Kill(red, it, 2)
                ).accepted
            )
        }
    }

    @Test
    fun balancingRetainsReturningFightersAndCountsTheTenBlockBoundary() {
        val policy = BattlePlayerPolicy(config, Random(42))
        assertEquals(
            blue.team,
            policy.assign(red.team, false, sequenceOf(red.team))
        )
        assertEquals(
            red.team,
            policy.assign(red.team, true, sequenceOf(red.team))
        )
        assertEquals(
            red.team,
            policy.assign(null, false, sequenceOf(red.team, blue.team))
        )
        val point = Point(UUID.randomUUID(), 0.0, 10.0, 0.0)
        val other = point.copy(x = 40.0)
        val nearby = listOf(point.copy(x = 10.0), other.copy(world = UUID.randomUUID()))
        assertEquals(1, policy.spawn(listOf(point, other), nearby))
    }

}
