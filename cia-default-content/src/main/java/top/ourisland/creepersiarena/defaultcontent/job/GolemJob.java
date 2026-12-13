package top.ourisland.creepersiarena.defaultcontent.job;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.defaultcontent.job.skill.golem.Skill1;
import top.ourisland.creepersiarena.defaultcontent.job.skill.golem.Skill2;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;

@CiaJobDef(id = "cia:golem")
public class GolemJob extends BuiltinJob {

    public GolemJob() {
        super(JobEquipment.GOLEM, Skill1.class, Skill2.class);
    }

    @Override
    public ItemStack display() {
        return BuiltinItemFactory.skillItem(
                Material.DIAMOND_AXE,
                "戈仑石人",
                BuiltinItemFactory.lore("✎ 高伤害低攻速，有一定抗击打能力")
        );
    }

}
