package top.ourisland.creepersiarena.api.game.death

import org.bukkit.entity.Player

@JvmRecord
data class DeathResult(
    val victim: Player,
    val killer: Player?,
    val causeId: DeathCauseId,
    val selfKill: Boolean,
    val hasKiller: Boolean,
    val killerStreakAfterKill: Int,
    val victimStreakBeforeDeath: Int,
    val label: DeathMessageLabel
) {

    init {
        require(!hasKiller || killer != null) { "killer is required when hasKiller is true" }
        require(hasKiller || killer == null) { "killer must be null when hasKiller is false" }
    }

}
