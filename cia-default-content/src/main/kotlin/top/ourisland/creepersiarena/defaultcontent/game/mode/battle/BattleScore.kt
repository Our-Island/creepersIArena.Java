package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import top.ourisland.creepersiarena.api.game.team.TeamId

internal class BattleScore private constructor(
    val progress: Int,
    private val kills: Map<Int, Int>,
) {

    constructor() : this(0, emptyMap())

    fun killsFor(team: Int): Int =
        kills[team] ?: 0

    fun recordKill(
        team: Int,
        points: Int,
        target: Int
    ) =
        BattleScore(
            (progress + points).coerceAtMost(target),
            kills + (team to (killsFor(team) + 1))
        )

    companion object {

        @JvmStatic
        fun creditedTeam(killer: TeamId?, victim: TeamId?, maxTeam: Int): Int? {
            return if (killer != null && killer == victim) {
                null
            } else {
                killer?.number()?.orElse(0)?.coerceIn(1, maxTeam) ?: 0
            }
        }

    }

}
