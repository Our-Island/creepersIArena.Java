package top.ourisland.creepersiarena.defaultcontent.job.skill.avenger

import org.bukkit.Material
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.AvengerJob
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.EntityStateUtils

@CiaSkillDef(
    id = "cia:avenger/revenge_grasp",
    job = DefaultJobIds.AVENGER_VALUE,
    type = SkillType.PASSIVE,
    slot = 8
)
class RevengeGraspSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.tickEvery(5))

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.NETHER_WART,
                "不灭之握",
                listOf("✎ 低生命值切换为复仇形态", "❃ 被动"),
            )
        }

    @Suppress("UsePropertyAccessSyntax")
    override fun executor(): ISkillExecutor = ISkillExecutor { context, _ ->
        val player = requireNotNull(context.player)
        val armorKey = builtinKey("avenger_armor_until")
        val revenge = player.health <= 10.0
        val rageArmor = EntityStateUtils.isTimedActive(player.persistentDataContainer, armorKey)
        player.inventory.setItem(0, AvengerJob.buildWeapon(revenge))
        player.inventory.setHelmet(AvengerJob.buildHelmet(revenge))
        player.inventory.setChestplate(AvengerJob.buildChest(null, rageArmor))
        if (!rageArmor) {
            EntityStateUtils.clearTimed(player.persistentDataContainer, armorKey)
        }
    }

}
