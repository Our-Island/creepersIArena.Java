package top.ourisland.creepersiarena.defaultcontent.job.skill.moison

import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Arrow
import org.bukkit.entity.Player
import org.bukkit.entity.SpectralArrow
import org.bukkit.persistence.PersistentDataType
import org.bukkit.util.Vector
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey

internal object MoisonProjectileSupport {

    fun consumeSpectralReserve(
        store: ISkillStateStore,
        player: Player,
        nowTick: Long
    ): Boolean {
        if (store.isCoolingDown(
                player.uniqueId,
                DefaultSkillIds.MOISON_SPECTRAL_RESERVE,
                nowTick
            )
        ) {
            return false
        }
        store.cooldownEndsAtTick(
            player.uniqueId,
            DefaultSkillIds.MOISON_SPECTRAL_RESERVE,
            nowTick + 12L * 20L,
        )
        return true
    }

    fun shoot(
        player: Player,
        sourceId: SkillId,
        spectral: Boolean,
        direction: Vector,
        speed: Double,
        damage: Double,
    ) {
        val location = player.eyeLocation.add(direction.clone().multiply(0.6))
        val type = if (spectral) SpectralArrow::class.java else Arrow::class.java
        val arrow = player.world.spawn(location, type) {
            it.shooter = player
            it.velocity = direction.clone().multiply(speed)
            it.pierceLevel = 0
            it.isCritical = false
            it.pickupStatus = AbstractArrow.PickupStatus.DISALLOWED
            if (spectral) {
                it.persistentDataContainer.set(
                    builtinKey("moison_spectral"),
                    PersistentDataType.BYTE,
                    1.toByte()
                )
            }
            BuiltinDamageAttributionMarker.markEntitySource(
                it,
                player,
                causeIdFor(sourceId),
                sourceId
            )
        }
        arrow.damage = damage
    }

    private fun causeIdFor(sourceId: SkillId): DeathCauseId =
        if (DefaultSkillIds.MOISON_VOLLEY == sourceId)
            DefaultContentDeathCauses.moisonArrow2
        else
            DefaultContentDeathCauses.moisonArrow1

}
