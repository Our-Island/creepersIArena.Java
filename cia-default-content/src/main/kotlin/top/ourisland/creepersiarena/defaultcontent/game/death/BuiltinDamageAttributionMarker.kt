package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.persistence.PersistentDataContainer
import org.bukkit.persistence.PersistentDataType
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec
import java.util.*

internal object BuiltinDamageAttributionMarker {

    data class MarkedDamageSource(
        val ownerId: UUID,
        val causeId: DeathCauseId,
        val sourceSkillId: SkillId?,
    )

    fun markEntitySource(
        entity: Entity,
        owner: Player,
        causeId: DeathCauseId,
        sourceSkillId: SkillId? = null,
    ) {
        write(
            entity.persistentDataContainer,
            owner.uniqueId,
            causeId,
            sourceSkillId,
        )
        SkillEntities.track(entity, owner.uniqueId)
    }

    private fun write(
        container: PersistentDataContainer,
        ownerId: UUID,
        causeId: DeathCauseId,
        sourceSkillId: SkillId?,
    ) {
        container.set(
            builtinKey("death_source_owner"),
            PersistentDataType.STRING,
            ownerId.toString(),
        )
        CiaIdPdcCodec.write(container, builtinKey("death_cause_id"), causeId)
        if (sourceSkillId == null) {
            container.remove(builtinKey("death_source_skill"))
        } else {
            CiaIdPdcCodec.write(
                container,
                builtinKey("death_source_skill"),
                sourceSkillId,
            )
        }
    }

    fun markNextDamage(
        victim: Player,
        attacker: Player,
        causeId: DeathCauseId,
        sourceSkillId: SkillId? = null,
    ) {
        write(
            victim.persistentDataContainer,
            attacker.uniqueId,
            causeId,
            sourceSkillId,
        )
        victim.persistentDataContainer.set(
            builtinKey("death_next_damage"),
            PersistentDataType.BYTE,
            1.toByte(),
        )
    }

    fun readEntitySource(entity: Entity): MarkedDamageSource? =
        read(entity.persistentDataContainer)

    private fun read(container: PersistentDataContainer): MarkedDamageSource? {
        val ownerRaw = container.get(
            builtinKey("death_source_owner"),
            PersistentDataType.STRING,
        )
        if (ownerRaw == null) return null
        try {
            val ownerId = UUID.fromString(ownerRaw)
            val causeId = CiaIdPdcCodec.read(
                container,
                builtinKey("death_cause_id"),
                DeathCauseId::of,
            )
            if (causeId == null) return null
            val skillId = CiaIdPdcCodec.read(
                container,
                builtinKey("death_source_skill"),
                SkillId::of,
            )
            return MarkedDamageSource(ownerId, causeId, skillId)
        } catch (_: IllegalArgumentException) {
            return null
        }
    }

    fun consumeNextDamage(victim: Player): MarkedDamageSource? {
        val container = victim.persistentDataContainer
        if (!container.has(
                builtinKey("death_next_damage"),
                PersistentDataType.BYTE,
            )
        ) {
            return null
        }
        val marked = read(container)
        clearNextDamage(victim)
        return marked
    }

    fun clearNextDamage(player: Player) {
        val container = player.persistentDataContainer
        container.remove(builtinKey("death_next_damage"))
        container.remove(builtinKey("death_source_owner"))
        container.remove(builtinKey("death_cause_id"))
        container.remove(builtinKey("death_source_skill"))
    }

}
