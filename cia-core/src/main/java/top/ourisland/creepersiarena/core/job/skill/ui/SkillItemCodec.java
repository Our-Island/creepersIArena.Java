package top.ourisland.creepersiarena.core.job.skill.ui;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import top.ourisland.creepersiarena.api.skill.SkillId;
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec;

import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class SkillItemCodec {

    private final NamespacedKey skillIdKey;
    private final NamespacedKey slotKey;

    public SkillItemCodec(@NonNull Plugin plugin) {
        Objects.requireNonNull(plugin, "plugin is marked non-null but is null");
        this.skillIdKey = new NamespacedKey(plugin, "skill_id");
        this.slotKey = new NamespacedKey(plugin, "skill_slot");
    }

    public void markSkill(
            ItemStack item,
            SkillId skillId,
            int uiSlot
    ) {
        if (item == null || skillId == null) {
            return;
        }
        var meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        CiaIdPdcCodec.write(meta.getPersistentDataContainer(), skillIdKey, skillId);
        meta.getPersistentDataContainer().set(slotKey, PersistentDataType.INTEGER, uiSlot);
        item.setItemMeta(meta);
    }

    public int readUiSlot(ItemStack item) {
        if (item == null) {
            return -1;
        }
        var meta = item.getItemMeta();
        if (meta == null) {
            return -1;
        }
        Integer value = meta.getPersistentDataContainer().get(slotKey, PersistentDataType.INTEGER);
        return value == null
                ? -1
                : value;
    }

    public boolean isSkillItem(ItemStack item) {
        return readSkillId(item) != null;
    }

    public @Nullable SkillId readSkillId(ItemStack item) {
        if (item == null) {
            return null;
        }
        var meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        try {
            return CiaIdPdcCodec.read(meta.getPersistentDataContainer(), skillIdKey, SkillId::of);
        } catch (IllegalArgumentException _) {
            return null;
        }
    }

}
