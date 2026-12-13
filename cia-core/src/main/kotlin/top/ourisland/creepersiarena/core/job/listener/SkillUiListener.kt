package top.ourisland.creepersiarena.core.job.listener

import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.HIGHEST
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.event.impl.InteractEvent
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime
import top.ourisland.creepersiarena.core.job.skill.ui.SkillItemCodec
import java.util.function.LongSupplier

class SkillUiListener(
    private val sessions: PlayerSessionStore,
    private val codec: SkillItemCodec,
    private val runtime: SkillRuntime,
    private val plugin: Plugin,
    private val nowTick: LongSupplier,
    private val rest: IRestStateService?,
) : Listener {

    private fun inGame(player: Player) =
        sessions.get(player)?.state() == PlayerState.IN_GAME

    @EventHandler(priority = HIGHEST)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND || event.action == Action.PHYSICAL) return
        val player = event.player
        if (!inGame(player)) return
        val item = event.item ?: return
        val skill = codec.readSkillId(item) ?: return
        if (!runtime.isRuntimeEnabled(player, "skill_interact")) return

        event.isCancelled = true
        rest?.breakRest(player, "used_skill")
        val tick = nowTick.asLong
        runtime.handle(
            SkillContext(
                player,
                plugin,
                InteractEvent(event.action, true),
                item,
                skill,
                tick,
                runtime.skillConfig(),
            )
        )
    }

    @EventHandler(ignoreCancelled = true)
    fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        if (!inGame(player)) return
        if (codec.isSkillItem(event.currentItem) || codec.isSkillItem(event.cursor)) {
            event.isCancelled = true
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (inGame(player) && codec.isSkillItem(event.oldCursor)) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onSwap(event: PlayerSwapHandItemsEvent) {
        if (inGame(event.player)) event.isCancelled = true
    }

}
