package top.ourisland.creepersiarena.api.economy.cosmetic

import org.bukkit.Location
import org.bukkit.entity.Player
import java.util.*

@ConsistentCopyVisibility
data class ParticleCosmeticContext private constructor(
    val player: Player?,
    val origin: Location?,
    val viewers: List<Player>,
    val random: Random,
    val currentTick: Long
) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            player: Player?,
            origin: Location?,
            viewers: Collection<Player>?,
            random: Random?,
            currentTick: Long
        ): ParticleCosmeticContext =
            @Suppress("RemoveRedundantQualifierName")
            ParticleCosmeticContext(
                player,
                origin,
                java.util.List.copyOf(viewers.orEmpty()),
                random ?: Random(),
                currentTick
            )

    }

}
