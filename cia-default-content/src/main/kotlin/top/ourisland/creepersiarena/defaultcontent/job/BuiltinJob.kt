package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.game.player.PlayerSession
import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.metadata.SkillMetadata
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.extension.api.JobDefinition
import top.ourisland.creepersiarena.extension.api.SkillSlot
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

abstract class BuiltinJob protected constructor(
    private val equipment: JobEquipment,
    vararg skills: Class<out ISkillDefinition>,
) : IJob {

    val definition = JobDefinition(
        id().contentId(),
        skills
                .map {
                    val skill = SkillMetadata.of(it)
                    require(skill.job() == id()) { "Unexpected owner for ${skill.id()}" }
                    SkillSlot(skill.id().contentId(), skill.slot())
                }
                .sortedBy { it.slot },
        equipment.templates,
        emptyList(),
    )

    final override fun armorTemplate() =
        armorTemplate(null)

    final override fun armorTemplate(session: PlayerSession?) =
        materialize(session, 36..39)

    final override fun hotbarTemplate(session: PlayerSession?) =
        materialize(session, 0..8)

    private fun materialize(session: PlayerSession?, slots: IntRange): Array<ItemStack?> =
        arrayOfNulls<ItemStack>(slots.count())
                .apply {
                    definition.equipment.forEach {
                        if (it.slot in slots) {
                            this[it.slot - slots.first] =
                                equipment.build(it, session?.selectedTeam())
                        }
                    }
                }

    private fun CiaResourceId.contentId() =
        ContentId(Namespace(namespace().value()), path().value())

}
