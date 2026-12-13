package top.ourisland.creepersiarena.defaultcontent.job;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.Skill1;
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.Skill2;
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.Skill3;
import top.ourisland.creepersiarena.defaultcontent.job.skill.wolong.Skill4;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory;

import java.util.Map;

@CiaJobDef(id = "cia:wolong")
public class WolongJob extends BuiltinJob {

    public WolongJob() {
        super(JobEquipment.WOLONG, Skill1.class, Skill2.class, Skill3.class, Skill4.class);
    }

    public static ItemStack buildFan() {
        return BuiltinItemFactory.weapon(
                Material.BRUSH,
                "朱雀羽扇",
                BuiltinItemFactory.lore(
                        "❈ 附魔 火焰附加 Ⅰ",
                        "✎ 伤害 4 / 攻速 1.2",
                        "❃ 左键使用",
                        "",
                        "✎ 先向后移动，后向前方弹跳",
                        "❃ 右键使用",
                        "❃ 5 秒冷却"
                ),
                3.0,
                -2.8,
                Map.of(Enchantment.FIRE_ASPECT, 1)
        );
    }

    @Override
    public ItemStack display() {
        return BuiltinItemFactory.skillItem(
                Material.BRUSH,
                "卧龙",
                BuiltinItemFactory.lore("✎ 近战远程都有一技之长")
        );
    }

}
