package top.ourisland.creepersiarena.defaultcontent.job.skill.wolong

import org.bukkit.Material
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.*
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.api.skill.runtime.SkillActivationRejectedException
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem

@CiaSkillDef(
    id = "cia:wolong/empty_fort",
    job = DefaultJobIds.WOLONG_VALUE,
    type = SkillType.PASSIVE,
    slot = 8,
    defaultCooldown = 20
)
class StratagemEmptyFortSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.tickEvery(10))

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.STRING,
                "空城计",
                listOf(
                    "✎ 当三个主动技能都在冷却时自动触发",
                    "✎ 使三者冷却各减少 4 秒",
                    "❃ 被动",
                    "❃ 20 秒冷却",
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, store ->
            val player = requireNotNull(context.player)
            val now = context.nowTick
            val allCooling = TARGETS.all {
                store.isCoolingDown(
                    player.uniqueId,
                    it,
                    now
                )
            }
            if (!allCooling) throw SkillActivationRejectedException.reject()
            TARGETS.forEach { id ->
                val end = store.cooldownEndsAtTick(player.uniqueId, id)
                store.cooldownEndsAtTick(
                    player.uniqueId,
                    id,
                    maxOf(now, end - 80L)
                )
            }
        }

    companion object {

        private val TARGETS: List<SkillId> = listOf(
            DefaultSkillIds.WOLONG_FAN_DASH,
            DefaultSkillIds.WOLONG_SKY_LANTERN,
            DefaultSkillIds.WOLONG_REPEATING_CROSSBOW,
        )

    }

}
