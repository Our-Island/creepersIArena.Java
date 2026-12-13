package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.damage.DamageSource
import org.bukkit.damage.DamageType
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.MONITOR
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.inventory.*
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.game.player.PlayerSession
import top.ourisland.creepersiarena.api.game.player.PlayerState.HUB
import top.ourisland.creepersiarena.api.game.player.PlayerState.IN_GAME

internal class ModeScenarioInputs : Listener {

    private var target: Player? = null
    private var cancelled: Boolean? = null

    @EventHandler(priority = MONITOR)
    fun observe(event: EntityDamageByEntityEvent) {
        if (event.entity === target) cancelled = event.isCancelled
    }

    fun attack(
        attacker: Player,
        victim: Player,
        expected: Boolean
    ) {
        val damage = DamageSource.builder(DamageType.PLAYER_ATTACK)
                .withCausingEntity(attacker)
                .withDirectEntity(attacker)
                .build()
        target = victim
        cancelled = null
        val health = victim.health
        try {
            victim.noDamageTicks = 0
            victim.damage(1.0, damage)
            check(cancelled == expected) { "Expected PvP cancellation $expected, got $cancelled" }
        } finally {
            target = null
            victim.health = health
            victim.noDamageTicks = 0
        }
    }

    fun placement(player: Player, block: Block, expected: Boolean) {
        val event = BlockPlaceEvent(
            block,
            block.state,
            block.getRelative(BlockFace.DOWN),
            ItemStack.of(Material.STONE),
            player,
            true,
            EquipmentSlot.HAND
        )
        event.callEvent()
        check(event.isCancelled == expected)
    }

    fun ready(player: Player, session: PlayerSession) {
        val view = player.openInventory
        val button = checkNotNull(player.inventory.getItem(0))
        check(button.type == Material.GRAY_DYE)
        val hotbar = (0 until view.countSlots()).first {
            view.getInventory(it) == view.bottomInventory && view.convertSlot(it) == 0
        }

        fun drag(slot: Int, expected: Boolean) {
            val item = ItemStack.of(Material.APPLE)
            val event = InventoryDragEvent(
                view,
                null,
                item,
                false,
                mapOf(slot to item)
            )
            event.callEvent()
            check(event.isCancelled == expected)
        }

        drag(0, true)
        drag(hotbar, false)
        session.state(IN_GAME)
        drag(0, false)
        session.state(HUB)

        val click = InventoryClickEvent(
            view, InventoryType.SlotType.QUICKBAR, hotbar,
            ClickType.LEFT, InventoryAction.PICKUP_ALL
        )
        click.callEvent()
        check(click.isCancelled && StealPlayerState.ready(session))
        val swap = PlayerSwapHandItemsEvent(player, ItemStack.empty(), button)
        swap.callEvent()
        check(swap.isCancelled && !StealPlayerState.ready(session))

        fun interact(action: Action, hand: EquipmentSlot) {
            PlayerInteractEvent(
                player,
                action,
                button,
                null,
                BlockFace.SELF,
                hand
            ).callEvent()
        }
        interact(Action.PHYSICAL, EquipmentSlot.HAND)
        interact(Action.RIGHT_CLICK_AIR, EquipmentSlot.OFF_HAND)
        check(!StealPlayerState.ready(session))
        interact(Action.RIGHT_CLICK_AIR, EquipmentSlot.HAND)
        check(player.inventory.getItem(0)?.type == Material.GREEN_DYE)
    }

}
