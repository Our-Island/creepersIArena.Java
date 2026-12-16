package top.ourisland.creepersiarena.defaultcontent.job.skill.moison

import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.util.Vector
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.ISkillExecutor
import top.ourisland.creepersiarena.api.skill.ISkillIcon
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.Triggers
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.job.utils.skillItem
import top.ourisland.creepersiarena.paper.api.PaperTasks

@CiaSkillDef(
    id = "cia:moison/volley",
    job = DefaultJobIds.MOISON_VALUE,
    type = SkillType.ACTIVE,
    slot = 1,
    defaultCooldown = 20
)
class PoisonVolleySkill : ISkillDefinition {

    override fun triggers(): List<ITrigger> =
        listOf(Triggers.interactRightClick())

    override fun icon(): ISkillIcon =
        ISkillIcon {
            skillItem(
                Material.TIPPED_ARROW,
                "放箭",
                listOf(
                    "✎ 五轮三连射，总计 15 发",
                    "✎ 命中减少技能 1 / 2 冷却 2 秒",
                    "❃ 右键使用",
                    "❃ 20 秒冷却",
                ),
            )
        }

    override fun executor(): ISkillExecutor =
        ISkillExecutor { context, store ->
            val player = requireNotNull(context.player)
            val spectral =
                MoisonProjectileSupport.consumeSpectralReserve(store, player, context.nowTick)
            val plugin = requireNotNull(context.plugin)
            var wave = 0
            PaperTasks.of(plugin).repeating(
                player,
                step@{ onlinePlayer, task ->
                    if (!onlinePlayer.isOnline || wave >= 5) {
                        task.close()
                        return@step
                    }
                    shootSpread(onlinePlayer, spectral, 0.0)
                    shootSpread(onlinePlayer, spectral, -0.12)
                    shootSpread(onlinePlayer, spectral, 0.12)
                    onlinePlayer.playSound(
                        onlinePlayer,
                        Sound.BLOCK_DISPENSER_DISPENSE,
                        SoundCategory.PLAYERS,
                        0.9f,
                        1.15f,
                    )
                    wave++
                },
                null,
                1L,
                4L,
            )
        }

    private fun shootSpread(
        player: Player,
        spectral: Boolean,
        yawOffset: Double
    ) {
        val direction = player.eyeLocation.direction.normalize()
        val side = direction.clone().crossProduct(Vector(0, 1, 0)).normalize().multiply(yawOffset)
        val finalDir = direction.clone().add(side).normalize()
        MoisonProjectileSupport.shoot(
            player,
            id(),
            spectral,
            finalDir,
            2.35,
            0.6
        )
    }

}
