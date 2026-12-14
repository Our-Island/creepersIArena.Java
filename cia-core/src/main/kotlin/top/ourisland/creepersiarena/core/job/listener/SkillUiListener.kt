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
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.event.impl.InteractEvent
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime
import top.ourisland.creepersiarena.core.job.skill.ui.SkillItemCodec
import top.ourisland.creepersiarena.game.api.PlayerState
import java.util.function.LongSupplier

class SkillUiListener(
    private val players: SessionRoster,
    private val codec: SkillItemCodec,
    private val runtime: SkillRuntime,
    private val plugin: Plugin,
    private val nowTick: LongSupplier,
    private val rest: IRestStateService?,
) : Listener {

    private fun inGame(player: Player) =
        players.state(player) == PlayerState.IN_GAME

    @EventHandler(priority = HIGHEST)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND || event.action == Action.PHYSICAL) return
        val player = event.player
        val entry = players.lookup(player) ?: return
        val member = entry.member
        if (member.state != PlayerState.IN_GAME || member.participation == null) return
        val item = event.item ?: return
        val skill = codec.readSkillId(item) ?: return
        if (!entry.roster.enabled(member, CoreAbilities.SKILL_RUNTIME)) return

        event.isCancelled = true
        rest?.breakRest(player, "used_skill")
        val tick = nowTick.asLong
        runtime.handle(
            member.job ?: return,
            SkillContext(
                player,
                plugin,
                InteractEvent(event.action, true),
                item,
                skill,
                tick,
                runtime.skillConfig(),
            ),
            entry.roster.enabled(member, CoreAbilities.SKILL_COOLDOWN),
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
