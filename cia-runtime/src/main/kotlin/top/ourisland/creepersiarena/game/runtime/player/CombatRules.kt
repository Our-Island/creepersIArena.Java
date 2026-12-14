package top.ourisland.creepersiarena.game.runtime.player

import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses

object CombatRules {

    const val HIT_WINDOW = 600L
    const val STREAK_WINDOW = 1200L

    fun cause(event: DeathCauseId?, recent: DeathCauseId?): DeathCauseId =
        when (event) {
            null, StandardDeathCauses.GENERIC,
            StandardDeathCauses.DIRECT_HIT ->
                recent ?: event ?: StandardDeathCauses.GENERIC

            else -> event
        }

    fun label(count: Int, ended: Int): DeathMessageLabel =
        when (count) {
            0 -> DeathMessageLabel.SUICIDE
            1 -> if (ended >= 3) DeathMessageLabel.SHUTDOWN else DeathMessageLabel.FIRST_BLOOD
            2 -> DeathMessageLabel.DOUBLE_KILL
            3 -> DeathMessageLabel.TRIPLE_KILL
            4 -> DeathMessageLabel.QUADRA_KILL
            5 -> DeathMessageLabel.PENTA_KILL
            in 6..8 -> DeathMessageLabel.ACE_ELITE
            else -> DeathMessageLabel.GODLIKE
        }

}
