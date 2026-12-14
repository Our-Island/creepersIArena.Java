package top.ourisland.creepersiarena.api.game.death

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.AbilityId

fun interface IDeathCleanupParticipant {

    fun abilityId(): AbilityId? =
        null

    fun cleanupAfterDeath(player: Player)

}
