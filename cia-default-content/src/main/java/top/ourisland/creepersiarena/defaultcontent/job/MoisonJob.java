package top.ourisland.creepersiarena.defaultcontent.job;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.Skill1;
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.Skill2;
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.Skill3;
import top.ourisland.creepersiarena.defaultcontent.job.skill.moison.Skill4;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;

@CiaJobDef(id = "cia:moison")
public class MoisonJob extends BuiltinJob {

    public MoisonJob() {
        super(JobEquipment.MOISON, Skill1.class, Skill2.class, Skill3.class, Skill4.class);
    }

    @Override
    public ItemStack display() {
        return BuiltinItemFactory.skillItem(
                Material.DISPENSER, "莫桑",
                BuiltinItemFactory.lore("✎ 使用机关发射箭矢")
        );
    }

}
