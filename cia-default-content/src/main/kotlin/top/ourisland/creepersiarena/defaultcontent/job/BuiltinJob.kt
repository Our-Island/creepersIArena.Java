package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.metadata.SkillMetadata
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.extension.api.JobDefinition
import top.ourisland.creepersiarena.extension.api.SkillSlot
import kotlin.reflect.KClass

abstract class BuiltinJob internal constructor(
    private val equipment: JobEquipment,
    vararg skills: KClass<out ISkillDefinition>,
) : IJob {

    val definition: JobDefinition = JobDefinition(
        id().key,
        skills.map {
            val skill = SkillMetadata.of(it.java)
            require(skill.job == id()) { "Unexpected owner for ${skill.id}" }
            SkillSlot(skill.id.key, skill.slot)
        }.sortedBy { it.slot },
        equipment.templates,
        emptyList(),
    )

    final override fun armorTemplate(team: TeamId?): Array<ItemStack?> =
        materialize(team, 36..39)

    final override fun hotbarTemplate(team: TeamId?): Array<ItemStack?> =
        materialize(team, 0..8)

    private fun materialize(team: TeamId?, slots: IntRange): Array<ItemStack?> =
        arrayOfNulls<ItemStack>(slots.count())
                .apply {
                    definition.equipment.forEach {
                        if (it.slot in slots) {
                            this[it.slot - slots.first] =
                                equipment.build(it, team)
                        }
                    }
                }

}
