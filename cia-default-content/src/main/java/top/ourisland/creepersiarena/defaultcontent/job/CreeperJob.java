package top.ourisland.creepersiarena.defaultcontent.job;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.defaultcontent.job.skill.creeper.Skill1;
import top.ourisland.creepersiarena.defaultcontent.job.skill.creeper.Skill2;
import top.ourisland.creepersiarena.defaultcontent.job.skill.creeper.Skill3;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;

@CiaJobDef(id = "cia:creeper")
public class CreeperJob extends BuiltinJob {

    public CreeperJob() {
        super(JobEquipment.CREEPER, Skill1.class, Skill2.class, Skill3.class);
    }

    @Override
    public ItemStack display() {
        return BuiltinItemFactory.skillItem(
                Material.REDSTONE,
                "苦力怕",
                BuiltinItemFactory.lore("✎ 高额爆炸伤害与 AOE 同存")
        );
    }

}
