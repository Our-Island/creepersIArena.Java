package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.game.api.player.Point
import kotlin.random.Random

internal class BattlePlayerPolicy(
    private val config: BattleModeConfig,
    private val random: Random = Random.Default
) {

    private val numbers = 1..config.maxTeam
    val teams = numbers.map(TeamId::numbered)

    private fun number(team: TeamId?) =
        team?.number()?.orElse(0)?.takeIf { it in numbers }

    fun assign(
        request: TeamId?,
        returning: Boolean,
        others: Sequence<TeamId?>
    ): TeamId {
        val chosen = number(request)
        if (chosen != null && (returning || !config.forceBalancing))
            return TeamId.numbered(chosen)
        if (!config.teamAutoBalancing)
            return TeamId.numbered(chosen ?: numbers.random(random))

        val counts = others
                .mapNotNull(::number)
                .groupingBy { it }
                .eachCount()
        return TeamId.numbered(numbers.minBy { counts[it] ?: 0 })
    }

    fun spawn(spawns: List<Point>, players: List<Point>): Int {
        val counts = spawns.map { base ->
            players.count {
                val dx = it.x - base.x
                val dy = it.y - base.y
                val dz = it.z - base.z
                it.world == base.world && dx * dx + dy * dy + dz * dz <= 100.0
            }
        }
        val minimum = counts.min()
        return counts.indices.filter { counts[it] == minimum }.random(random)
    }

    companion object {

        fun cancelDamage(attacker: Fighter?, target: Fighter?): Boolean =
            when {
                attacker == null || target == null -> attacker != target
                else -> attacker.team != null && attacker.team == target.team
            }

    }

}
