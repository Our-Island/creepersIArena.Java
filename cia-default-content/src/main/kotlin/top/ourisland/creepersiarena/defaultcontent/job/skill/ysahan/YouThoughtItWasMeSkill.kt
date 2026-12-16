package top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan

import org.bukkit.Material
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaSkillDef(
    id = "cia:ysahan/it_was_me",
    job = DefaultJobIds.YSAHAN_VALUE,
    type = SkillType.PASSIVE,
    slot = 8
)
class YouThoughtItWasMeSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        emptyList()

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.STRING,
                "是我干的",
                listOf("✎ 技能会使目标发光 1 秒", "✎ 普攻会使自己发光 1 秒", "❃ 被动"),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { _, _ -> }

}
