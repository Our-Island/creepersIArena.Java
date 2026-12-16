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
import top.ourisland.creepersiarena.defaultcontent.job.utils.safeForwardBlink
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.EntityStateUtils

@CiaSkillDef(
    id = "cia:avenger/blood_blink",
    job = DefaultJobIds.AVENGER_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 8
)
class BloodBlinkSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon = ISkillIcon {
        skillItem(
            Material.BLAZE_POWDER,
            "嗜血闪现",
            listOf(
                "✎ 向前闪现至多 3.5 格",
                "✎ 获得 6 秒不灭之甲",
                "❃ 右键使用",
                "❃ 8 秒冷却"
            ),
        )
    }

    @Suppress("UsePropertyAccessSyntax")
    override fun executor(): ISkillExecutor = ISkillExecutor { context, _ ->
        val player = requireNotNull(context.player)
        val dest = player.safeForwardBlink(3.5)
        player.teleport(dest)
        player.velocity = player.location.direction.normalize().multiply(0.15)
        EntityStateUtils.markTimed(
            player.persistentDataContainer,
            builtinKey("avenger_armor_until"),
            6000L,
        )
        player.inventory.setChestplate(AvengerJob.buildChest(null, true))
    }

}
