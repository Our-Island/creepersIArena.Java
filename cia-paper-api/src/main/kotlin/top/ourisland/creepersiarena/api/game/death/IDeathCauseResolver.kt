package top.ourisland.creepersiarena.api.game.death

import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent
import java.util.*

interface IDeathCauseResolver {

    fun resolveDamage(
        event: EntityDamageEvent,
        victim: Player
    ): Optional<DeathAttribution>

    fun resolveDeath(
        event: PlayerDeathEvent,
        victim: Player,
        lastAttribution: DeathAttribution?
    ): Optional<DeathCauseId>

}
