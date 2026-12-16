package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.attribute.Attribute
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.persistence.PersistentDataType
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.game.death.IDeathCleanupParticipant
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.paper.api.AttributeUtils
import top.ourisland.creepersiarena.paper.api.PaperTasks
import java.util.*

internal class BuiltinDeathCleanupParticipant(
    private val skillStateStore: ISkillStateStore,
    private val tasks: PaperTasks,
) : IDeathCleanupParticipant {

    override fun abilityId(): AbilityId =
        DefaultContentAbilities.BUILTIN_DEATH_CLEANUP

    override fun cleanupAfterDeath(player: Player) {
        BuiltinDamageAttributionMarker.clearNextDamage(player)
        clearPlayerState(player)
        clearBuiltinSkillCooldowns(player.uniqueId)
        cleanupOwnedSkillEntities(player)
    }

    private fun clearPlayerState(player: Player) {
        val container = player.persistentDataContainer
        container.remove(builtinKey("avenger_armor_until"))
        container.remove(builtinKey("golem_last_target"))
        container.remove(builtinKey("ysahan_whale_until"))
        container.remove(builtinKey("ysahan_whale_task"))
        AttributeUtils.setBaseValue(player, 1.0, Attribute.SCALE)
    }

    private fun clearBuiltinSkillCooldowns(playerId: UUID) =
        BUILTIN_SKILL_IDS.forEach { skillId ->
            skillStateStore.cooldownEndsAtTick(
                playerId,
                skillId,
                0L
            )
        }

    private fun cleanupOwnedSkillEntities(player: Player) {
        val owner = player.uniqueId.toString()
        SkillEntities.cleanup(
            player,
            tasks,
        ) {
            if (!isOwnedBuiltinSkillEntity(it, owner))
                return@cleanup
            clearEntityState(it, owner)
            it.remove()
        }
    }

    private fun isOwnedBuiltinSkillEntity(entity: Entity, playerIdRaw: String): Boolean {
        val container = entity.persistentDataContainer
        val deathOwner = container.get(
            builtinKey("death_source_owner"),
            PersistentDataType.STRING
        )
        if (playerIdRaw == deathOwner) return true
        return CREEPER_FIREWORK_OWNER_TAG_PREFIX + playerIdRaw in entity.scoreboardTags
    }

    private fun clearEntityState(entity: Entity, playerIdRaw: String) {
        val container = entity.persistentDataContainer
        container.remove(builtinKey("death_next_damage"))
        container.remove(builtinKey("death_source_owner"))
        container.remove(builtinKey("death_cause_id"))
        container.remove(builtinKey("death_source_skill"))
        container.remove(builtinKey("moison_spectral"))
        entity.removeScoreboardTag(CREEPER_EXPLOSION_TAG)
        entity.removeScoreboardTag(CREEPER_FIREWORK_TAG)
        entity.removeScoreboardTag(CREEPER_FIREWORK_OWNER_TAG_PREFIX + playerIdRaw)
    }

    companion object {

        private const val CREEPER_EXPLOSION_TAG = "cia_skill_creeper_boom"
        private const val CREEPER_FIREWORK_TAG = "cia_skill3_fw"

        private const val CREEPER_FIREWORK_OWNER_TAG_PREFIX = "cia_skill3_owner:"

        private val BUILTIN_SKILL_IDS: List<SkillId> = listOf(
            DefaultSkillIds.AVENGER_BLOOD_BLINK,
            DefaultSkillIds.AVENGER_REVENGE_GRASP,
            DefaultSkillIds.BLOODLINE_BLOOD_ORB,
            DefaultSkillIds.BLOODLINE_LEAP,
            DefaultSkillIds.BLOODLINE_SPRINT,
            DefaultSkillIds.CREEPER_CREEPER,
            DefaultSkillIds.CREEPER_CROSSBOW,
            DefaultSkillIds.CREEPER_FIREWORKS,
            DefaultSkillIds.GOLEM_STONEFORM,
            DefaultSkillIds.GOLEM_RIFT_FANGS,
            DefaultSkillIds.MOISON_BLOWGUN,
            DefaultSkillIds.MOISON_VOLLEY,
            DefaultSkillIds.MOISON_SHADOWSTEP,
            DefaultSkillIds.MOISON_SPECTRAL_RESERVE,
            DefaultSkillIds.WOLONG_FAN_DASH,
            DefaultSkillIds.WOLONG_SKY_LANTERN,
            DefaultSkillIds.WOLONG_REPEATING_CROSSBOW,
            DefaultSkillIds.WOLONG_EMPTY_FORT,
            DefaultSkillIds.YSAHAN_PUMPKIN_TRICK,
            DefaultSkillIds.YSAHAN_WHALE,
            DefaultSkillIds.YSAHAN_IT_WAS_ME,
        )

    }

}
