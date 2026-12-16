package top.ourisland.creepersiarena.core.job.skill.ui

import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec

class SkillItemCodec(plugin: Plugin) {

    private val skillIdKey = NamespacedKey(plugin, "skill_id")
    private val slotKey = NamespacedKey(plugin, "skill_slot")

    fun markSkill(item: ItemStack?, skillId: SkillId?, uiSlot: Int) {
        if (item == null || skillId == null) {
            return
        }
        val meta = item.itemMeta ?: return
        CiaIdPdcCodec.write(meta.persistentDataContainer, skillIdKey, skillId)
        meta.persistentDataContainer.set(slotKey, PersistentDataType.INTEGER, uiSlot)
        item.itemMeta = meta
    }

    fun readUiSlot(item: ItemStack?): Int {
        if (item == null) {
            return -1
        }
        val meta = item.itemMeta ?: return -1
        val value = meta.persistentDataContainer.get(slotKey, PersistentDataType.INTEGER)
        return value ?: -1
    }

    fun isSkillItem(item: ItemStack?): Boolean =
        readSkillId(item) != null

    fun readSkillId(item: ItemStack?): SkillId? {
        if (item == null) {
            return null
        }
        val meta = item.itemMeta ?: return null
        return try {
            CiaIdPdcCodec.read(
                meta.persistentDataContainer,
                skillIdKey,
                SkillId::of,
            )
        } catch (_: IllegalArgumentException) {
            null
        }
    }

}
