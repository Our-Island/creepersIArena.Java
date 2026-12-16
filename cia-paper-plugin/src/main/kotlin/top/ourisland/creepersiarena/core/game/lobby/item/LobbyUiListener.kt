package top.ourisland.creepersiarena.core.game.lobby.item

import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.core.player.SessionRoster
import top.ourisland.creepersiarena.game.runtime.player.PlayerAction

class LobbyUiListener(
    private val codec: LobbyItemCodec,
    private val flow: SessionRoster,
) : Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onInteract(e: PlayerInteractEvent) {
        if (e.hand != EquipmentSlot.HAND) return
        when (e.action) {
            Action.RIGHT_CLICK_AIR, Action.RIGHT_CLICK_BLOCK,
            Action.LEFT_CLICK_AIR, Action.LEFT_CLICK_BLOCK -> Unit

            else -> return
        }
        val p = e.player
        val item = e.item
        if (!isLobbyUiItem(item)) {
            return
        }
        if (!flow.acceptsLobbyUiInput(p)) {
            return
        }
        e.isCancelled = true
        handleLobbyUiItem(p, item)
    }

    private fun isLobbyUiItem(item: ItemStack?): Boolean =
        item != null && (codec.readAction(item) != null || codec.readJobId(item) != null)

    private fun handleLobbyUiItem(p: Player, item: ItemStack?) {
        p.playSound(
            p,
            "minecraft:ui.button.click",
            SoundCategory.UI,
            1.0f,
            1.0f,
        )
        val entry = flow.lookup(p) ?: return
        if (!entry.roster.acceptsLobbyInput(entry.member)) return
        val action = when (codec.readAction(item)) {
            LobbyAction.JOB_PAGE_NEXT -> PlayerAction.NextPage
            LobbyAction.TEAM_CYCLE -> PlayerAction.CycleTeam
            LobbyAction.BACK_TO_HUB -> PlayerAction.Leave
            null -> PlayerAction.SelectJob(codec.readJobId(item) ?: return)
        }
        flow.submit(entry, action)
    }

    @EventHandler(ignoreCancelled = true)
    fun onClick(e: InventoryClickEvent) {
        val p = e.whoClicked as? Player ?: return
        if (!flow.acceptsLobbyUiInput(p)) {
            return
        }
        e.isCancelled = true
        val cur = e.currentItem
        if (!isLobbyUiItem(cur)) {
            return
        }
        handleLobbyUiItem(p, cur)
    }

    @EventHandler(ignoreCancelled = true)
    fun onDrag(e: InventoryDragEvent) {
        val p = e.whoClicked as? Player ?: return
        if (!flow.acceptsLobbyUiInput(p)) {
            return
        }
        e.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onSwap(e: PlayerSwapHandItemsEvent) {
        val p = e.player
        if (!flow.acceptsLobbyUiInput(p)) {
            return
        }
        e.isCancelled = true
        val mainHand = e.mainHandItem
        if (!mainHand.type.isAir && isLobbyUiItem(mainHand)) {
            handleLobbyUiItem(p, mainHand)
        }
    }

}
