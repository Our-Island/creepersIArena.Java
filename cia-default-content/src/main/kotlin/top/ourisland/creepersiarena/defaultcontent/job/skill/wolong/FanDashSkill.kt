package top.ourisland.creepersiarena.defaultcontent.job.skill.wolong

import org.bukkit.Particle
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.WolongJob
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:wolong/fan_dash",
    job = DefaultJobIds.WOLONG_VALUE,
    type = SkillType.ACTIVE,
    slot = 0,
    defaultCooldown = 5
)
class FanDashSkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon { WolongJob.buildFan() }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, _ ->
            val player = requireNotNull(context.player)
            val direction = player.location.direction.normalize()
            player.velocity = direction.clone().multiply(-0.85).setY(0.2)
            player.world.spawnParticle(
                Particle.CLOUD,
                player.location.add(0.0, 1.0, 0.0),
                24,
                0.3,
                0.2,
                0.3,
                0.02,
            )
            val plugin = requireNotNull(context.plugin)
            PaperTasks.of(plugin).later(
                player,
                step@{ onlinePlayer, _ ->
                    if (!onlinePlayer.isOnline) return@step
                    onlinePlayer.velocity = direction.clone().multiply(1.1).setY(0.85)
                    onlinePlayer.world.spawnParticle(
                        Particle.EXPLOSION,
                        onlinePlayer.location.add(0.0, 1.0, 0.0),
                        1,
                        0.0,
                        0.0,
                        0.0,
                        0.0,
                    )
                },
                null,
                18L,
            )
        }

}
