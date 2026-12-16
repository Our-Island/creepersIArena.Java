package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

internal class StealReadyItemCodec {

    fun readyButton(ready: Boolean, readyCount: Int, neededCount: Int): ItemStack {
        val item = ItemStack(if (ready) Material.GREEN_DYE else Material.GRAY_DYE)
        val meta = item.itemMeta
        if (meta != null) {
            meta.displayName(
                if (ready) Component.text(
                    "已准备：点击取消",
                    NamedTextColor.GREEN
                ) else Component.text("未准备：点击准备", NamedTextColor.GRAY),
            )
            meta.lore(
                listOf(
                    Component.text(
                        "当前已准备: ${maxOf(0, readyCount)} / 需要 ${maxOf(1, neededCount)}",
                        NamedTextColor.WHITE,
                    ),
                    Component.text(
                        "/cia join 也只会切换为准备，不会传送",
                        NamedTextColor.GRAY
                    ),
                    Component.text(
                        "偷窃模式开局后才会进入导览/选职业/回合",
                        NamedTextColor.DARK_GRAY
                    ),
                ),
            )
            @Suppress("UsePropertyAccessSyntax")
            meta.setEnchantmentGlintOverride(ready)
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS)
            meta.persistentDataContainer.set(
                READY_ACTION_KEY,
                PersistentDataType.STRING,
                TOGGLE_READY,
            )
            item.itemMeta = meta
        }
        return item
    }

    fun isReadyButton(item: ItemStack?): Boolean {
        if (item == null || item.type.isAir) return false
        val meta = item.itemMeta ?: return false
        val action = meta.persistentDataContainer.get(
            READY_ACTION_KEY,
            PersistentDataType.STRING
        )
        return TOGGLE_READY == action
    }

    companion object {

        private val READY_ACTION_KEY: NamespacedKey =
            NamespacedKey("creepersiarena", "steal_ready_action")

        private const val TOGGLE_READY = "toggle_ready"

    }

}
