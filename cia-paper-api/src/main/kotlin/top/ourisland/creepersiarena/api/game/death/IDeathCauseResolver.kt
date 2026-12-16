package top.ourisland.creepersiarena.api.game.death

import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent

interface IDeathCauseResolver {

    fun resolveDamage(
        event: EntityDamageEvent,
        victim: Player
    ): DeathAttribution?

    fun resolveDeath(
        event: PlayerDeathEvent,
        victim: Player,
        lastAttribution: DeathAttribution?
    ): DeathCauseId?

}
