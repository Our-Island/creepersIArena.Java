package top.ourisland.creepersiarena.defaultcontent.job;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan.Skill1;
import top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan.Skill2;
import top.ourisland.creepersiarena.defaultcontent.job.skill.ysahan.Skill3;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;

@CiaJobDef(id = "cia:ysahan")
public class YsahanJob extends BuiltinJob {

    public YsahanJob() {
        super(JobEquipment.YSAHAN, Skill1.class, Skill2.class, Skill3.class);
    }

    @Override
    public ItemStack display() {
        return BuiltinItemFactory.skillItem(
                Material.FISHING_ROD, "鱼嘶瀚",
                BuiltinItemFactory.lore("✎ 击退与拉扯，隐身与变大")
        );
    }

}
