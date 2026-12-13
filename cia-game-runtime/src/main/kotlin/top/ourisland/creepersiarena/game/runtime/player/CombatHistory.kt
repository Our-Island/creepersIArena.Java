package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.game.api.GameEffect
import top.ourisland.creepersiarena.game.api.Participation

data class DeathResult(
    val victim: Participation,
    val killer: Participation?,
    val killerStreak: Int,
    val endedStreak: Int,
    val label: DeathMessageLabel,
    val cause: DeathCauseId,
    val friendlyFire: Boolean
) : GameEffect

class CombatHistory internal constructor(
    val tick: Long = 0,
    private val hits: Map<Participation, Hit> = emptyMap(),
    private val streaks: Map<Participation, Streak> = emptyMap()
) {

    internal data class Hit(
        val damage: PlayerAction.Damage,
        val tick: Long
    )

    internal data class Streak(
        val count: Int,
        val tick: Long
    )

    fun attacker(victim: Participation) =
        hits[victim]?.damage?.attacker

    fun streak(player: Participation) =
        streaks[player]?.count ?: 0

    internal fun damage(
        victim: Participation,
        action: PlayerAction.Damage
    ): CombatHistory {
        val previous = hits[victim]?.damage
        val effective = if (
            action.environmental
            && action.attacker == null
            && previous?.attacker != null
            && previous.attacker != victim
        ) {
            action.copy(
                attacker = previous.attacker,
                friendlyFire = previous.friendlyFire
            )
        } else {
            action
        }
        return CombatHistory(
            tick,
            hits + (victim to Hit(effective, tick)),
            streaks
        )
    }

    internal fun death(
        victim: Participation,
        streaksEnabled: Boolean,
        event: PlayerAction.Death
    ): Pair<CombatHistory, DeathResult> {
        val damage = hits[victim]?.damage
        val killer = (damage?.attacker ?: event.fallback)
                ?.takeUnless { it == victim }
        val cause = when (event.cause) {
            null,
            StandardDeathCauses.GENERIC,
            StandardDeathCauses.DIRECT_HIT ->
                damage?.cause
                    ?: event.cause
                    ?: StandardDeathCauses.GENERIC

            else -> event.cause
        }

        val friendly = damage?.friendlyFire == true
        if (!streaksEnabled) {
            val label = when (killer) {
                null -> DeathMessageLabel.SUICIDE
                else -> DeathMessageLabel.KILL
            }
            return CombatHistory(
                tick,
                hits - victim,
                streaks
            ) to DeathResult(
                victim,
                killer,
                0,
                0,
                label,
                cause,
                friendly
            )
        }

        val count = when (killer) {
            null -> 0
            else -> streak(killer) + 1
        }
        val ended = streak(victim)
        val label = when (count) {
            0 -> DeathMessageLabel.SUICIDE
            1 -> when {
                ended >= 3 -> DeathMessageLabel.SHUTDOWN
                else -> DeathMessageLabel.FIRST_BLOOD
            }

            2 -> DeathMessageLabel.DOUBLE_KILL
            3 -> DeathMessageLabel.TRIPLE_KILL
            4 -> DeathMessageLabel.QUADRA_KILL
            5 -> DeathMessageLabel.PENTA_KILL
            in 6..8 -> DeathMessageLabel.ACE_ELITE
            else -> DeathMessageLabel.GODLIKE
        }
        val next = (streaks - victim).toMutableMap()
        if (killer != null) next[killer] = Streak(count, tick)
        return CombatHistory(
            tick,
            hits - victim,
            next
        ) to DeathResult(
            victim,
            killer,
            count,
            ended,
            label,
            cause,
            friendly
        )
    }

    internal fun forget(player: Participation) =
        CombatHistory(
            tick,
            (hits - player).filterValues { it.damage.attacker != player },
            streaks - player
        )

    internal fun advance(): CombatHistory =
        (tick + 20).let { tick ->
            CombatHistory(
                tick,
                hits.filterValues { tick - it.tick <= 600 },
                streaks.filterValues { tick - it.tick <= 1200 }
            )
        }

}
