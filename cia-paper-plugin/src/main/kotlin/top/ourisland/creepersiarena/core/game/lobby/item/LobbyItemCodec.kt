package top.ourisland.creepersiarena.core.game.lobby.item

import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec

class LobbyItemCodec(plugin: Plugin) {

    private val actionKey = NamespacedKey(plugin, "lobby_action")
    private val jobIdKey = NamespacedKey(plugin, "lobby_job_id")
    private val pageKey = NamespacedKey(plugin, "lobby_job_page")

    fun markAction(item: ItemStack, action: LobbyAction): ItemStack {
        val meta = item.itemMeta
        meta.persistentDataContainer.set(actionKey, PersistentDataType.STRING, action.name)
        item.itemMeta = meta
        return item
    }

    fun readAction(item: ItemStack?): LobbyAction? {
        val name = item?.itemMeta?.persistentDataContainer
                ?.get(actionKey, PersistentDataType.STRING)
        return LobbyAction.entries.firstOrNull { it.name == name }
    }

    fun markJobId(item: ItemStack, jobId: JobId): ItemStack {
        val meta = item.itemMeta
        CiaIdPdcCodec.write(meta.persistentDataContainer, jobIdKey, jobId)
        item.itemMeta = meta
        return item
    }

    fun readJobId(item: ItemStack?): JobId? =
        when {
            item == null || !item.hasItemMeta() -> null
            else -> CiaIdPdcCodec.read(
                item.itemMeta.persistentDataContainer,
                jobIdKey,
                JobId::of,
            )
        }

    fun markJobPage(item: ItemStack, page: Int): ItemStack {
        val meta = item.itemMeta
        meta.persistentDataContainer.set(pageKey, PersistentDataType.INTEGER, page)
        item.itemMeta = meta
        return item
    }

    fun readJobPage(item: ItemStack?): Int? =
        item?.itemMeta?.persistentDataContainer?.get(pageKey, PersistentDataType.INTEGER)

}
