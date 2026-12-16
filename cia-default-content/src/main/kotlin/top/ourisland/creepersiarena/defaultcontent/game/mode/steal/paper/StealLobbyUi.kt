package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.GRAY
import net.kyori.adventure.text.format.NamedTextColor.GREEN
import org.bukkit.Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO
import org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING
import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.PlayerInventory
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.paper.api.LobbyKits

internal class StealLobbyUi(private val kits: LobbyKits) {

    private val items = StealReadyItemCodec()
    private val teams = listOf(StealTeam.RED.id, StealTeam.BLUE.id)

    fun isReadyButton(item: ItemStack?) =
        items.isReadyButton(item)

    fun refreshWaiting(
        player: Player,
        selection: LobbySelection,
        ready: Boolean,
        count: Int,
        required: Int,
    ) {
        val inventory = player.inventory
        if (!isReadyButton(inventory.getItem(0))) {
            kits.applyHubKit(
                player,
                selection,
                teams,
                false
            )
        }
        val desired = items.readyButton(ready, count, required)
        if (!desired.isSimilar(inventory.getItem(0)))
            inventory.setItem(0, desired)
    }

    fun decorate(
        inventory: PlayerInventory,
        ready: Boolean,
        count: Int,
        required: Int
    ) {
        inventory.setItem(
            0,
            items.readyButton(ready, count, required)
        )
    }

    fun joined(player: Player) {
        player.playSound(
            player,
            BLOCK_NOTE_BLOCK_PLING,
            SoundCategory.PLAYERS,
            1f,
            2f
        )
        player.sendActionBar(
            text(
                "✪ 你已准备加入偷窃模式，不会立即传送",
                GREEN
            )
        )
    }

    fun feedback(player: Player, ready: Boolean) {
        player.playSound(
            player,
            if (ready) BLOCK_NOTE_BLOCK_PLING else BLOCK_NOTE_BLOCK_DIDGERIDOO,
            SoundCategory.PLAYERS,
            1f,
            if (ready) 2f else 1f,
        )
        player.sendActionBar(
            if (ready) text("✪ 你已准备加入偷窃模式", GREEN)
            else text("✪ 你取消了准备", GRAY)
        )
    }

}
