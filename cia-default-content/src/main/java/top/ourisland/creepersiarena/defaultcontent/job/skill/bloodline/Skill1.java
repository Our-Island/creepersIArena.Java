package top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef;
import top.ourisland.creepersiarena.api.skill.ISkillDefinition;
import top.ourisland.creepersiarena.api.skill.ISkillExecutor;
import top.ourisland.creepersiarena.api.skill.ISkillIcon;
import top.ourisland.creepersiarena.api.skill.SkillType;
import top.ourisland.creepersiarena.api.skill.event.ITrigger;
import top.ourisland.creepersiarena.api.skill.event.Triggers;
import top.ourisland.creepersiarena.defaultcontent.game.death.DefaultContentDeathCauses;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinCombatUtils;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;
import top.ourisland.creepersiarena.paper.api.PaperTasks;

import java.util.List;

@CiaSkillDef(
        id = "cia:bloodline/blood_orb",
        job = "cia:bloodline",
        type = SkillType.ACTIVE,
        slot = 1,
        defaultCooldown = 13
)
public class Skill1 implements ISkillDefinition {

    @Override
    public List<ITrigger> triggers() {
        return List.of(Triggers.interactRightClick());
    }

    @Override
    public ISkillIcon icon() {
        return _ -> BuiltinItemFactory.skillItem(
                Material.MAGMA_CREAM,
                "吸血魔珠",
                BuiltinItemFactory.lore(
                        "✎ 连续发射 6 次吸血脉冲",
                        "✎ 命中越多，获得越多临时生命",
                        "❃ 右键使用",
                        "❃ 13 秒冷却"
                )
        );
    }

    @Override
    public ISkillExecutor executor() {
        return (ctx, _) -> {
            var p = ctx.player();
            var plugin = ctx.plugin();

            final int[] waves = {0};
            final int[] hits = {0};
            PaperTasks.of(plugin).repeating(
                    p,
                    (currentPlayer, task) -> {
                        if (!currentPlayer.isOnline() || waves[0] >= 6) {
                            task.close();
                            var bonus = Math.min(12.0, hits[0] * 2.0);
                            if (bonus > 0) {
                                double applied = Math.max(currentPlayer.getAbsorptionAmount(), bonus);
                                currentPlayer.setAbsorptionAmount(applied);
                                PaperTasks.of(plugin).later(currentPlayer, (onlinePlayer, _t) -> {
                                    if (onlinePlayer.isOnline() && onlinePlayer.getAbsorptionAmount() <= applied + 0.01) {
                                        onlinePlayer.setAbsorptionAmount(0.0);
                                    }
                                }, null, 100L);
                            }
                            return;
                        }
                        var target = BuiltinCombatUtils.rayOtherPlayer(currentPlayer, 14.0, 1.2);
                        currentPlayer.getWorld().spawnParticle(
                                Particle.CRIT,
                                currentPlayer.getEyeLocation().add(currentPlayer.getEyeLocation().getDirection().multiply(1.2)),
                                8,
                                0.1,
                                0.1,
                                0.1,
                                0.0
                        );
                        if (target != null) {
                            BuiltinCombatUtils.damage(
                                    currentPlayer,
                                    target,
                                    1.0,
                                    DefaultContentDeathCauses.bloodlineSkill1(),
                                    id()
                            );
                            BuiltinCombatUtils.glow(target, 20);
                            currentPlayer.addPotionEffect(new PotionEffect(
                                    PotionEffectType.STRENGTH,
                                    20,
                                    0,
                                    true,
                                    false,
                                    false
                            ));
                            hits[0]++;
                        }
                        waves[0]++;
                    },
                    null,
                    1L,
                    7L
            );
        };
    }

}
