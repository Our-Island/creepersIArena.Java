package top.ourisland.creepersiarena.defaultcontent.job;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline.Skill1;
import top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline.Skill2;
import top.ourisland.creepersiarena.defaultcontent.job.skill.bloodline.Skill3;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;

@CiaJobDef(id = "cia:bloodline")
public class BloodlineJob extends BuiltinJob {

    public BloodlineJob() {
        super(JobEquipment.BLOODLINE, Skill1.class, Skill2.class, Skill3.class);
    }

    @Override
    public ItemStack display() {
        return BuiltinItemFactory.skillItem(
                Material.MAGMA_CREAM,
                "血嗣",
                BuiltinItemFactory.lore("✎ 吸血转化为临时血量")
        );
    }

}
