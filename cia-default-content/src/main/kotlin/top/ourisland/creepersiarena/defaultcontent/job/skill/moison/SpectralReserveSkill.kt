package top.ourisland.creepersiarena.defaultcontent.job.skill.moison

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
    id = "cia:moison/spectral_reserve",
    job = DefaultJobIds.MOISON_VALUE,
    type = SkillType.PASSIVE,
    slot = 8,
    defaultCooldown = 12
)
class SpectralReserveSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        emptyList()

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.SPECTRAL_ARROW,
                "光灵储备",
                listOf("✎ 技能 1 与技能 2 可替换为光灵箭", "❃ 被动", "❃ 12 秒冷却"),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { _, _ -> }

}
