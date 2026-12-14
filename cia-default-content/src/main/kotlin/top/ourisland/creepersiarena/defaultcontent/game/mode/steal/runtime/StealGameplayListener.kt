package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.RED
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.HIGH
import org.bukkit.event.EventPriority.LOWEST
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_OBJECTIVE_FEEDBACK
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.StealMiningListener
import top.ourisland.creepersiarena.game.api.PlayerState.HUB
import top.ourisland.creepersiarena.game.api.PlayerState.IN_GAME
import top.ourisland.creepersiarena.game.api.player.ReadyRequests

internal class StealGameplayListener(
    private val current: () -> StealEffects.View?,
    private val ready: ReadyRequests,
    private val rest: IRestStateService?,
) : StealMiningListener<StealEffects.View>() {

    private val match get() = current()

    private fun StealEffects.View.inGame(player: Player) =
        roster.member(player.uniqueId)?.state == IN_GAME

    private fun StealEffects.View.toggleReady(player: Player) {
        val member = roster.member(player.uniqueId)
        if (member == null || member.state != HUB || !state.waiting) {
            player.sendActionBar(text("当前阶段不能切换准备", RED))
            return
        }
        ready.toggle(roster, member)
    }

    @EventHandler(priority = LOWEST)
    fun onReadyInteract(event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND || event.action == Action.PHYSICAL) return
        val current = match ?: return

        if (current.lobby.isReadyButton(event.item)) {
            event.isCancelled = true
            current.toggleReady(event.player)
            return
        }

        if (event.action != Action.LEFT_CLICK_BLOCK) return
        if (current.state.stage !is Stage.Playing) return

        val block = event.clickedBlock ?: return
        if (!isOre(block) || !current.arena.isRedstoneTarget(block)) return

        event.isCancelled = true
        mine(current, event.player, block)
    }

    override fun activeGame(player: Player) =
        match?.takeIf { it.inGame(player) }

    override fun target(game: StealEffects.View, block: Block) =
        game.state.stage is Stage.Playing && game.arena.isRedstoneTarget(block)

    override fun round(game: StealEffects.View) =
        game.session.mining.round(game.roster)

    override fun feedback(
        game: StealEffects.View,
        player: Player,
        decision: MiningRound.Decision
    ) {
        val roster = game.roster
        if (decision != MiningRound.Ineligible && roster.enabled(null, STEAL_OBJECTIVE_FEEDBACK)) {
            val audience = roster.members.values.mapNotNull {
                if (it.participation != null || it.state.isLobbyState)
                    Bukkit.getPlayer(it.connection.player.value)
                else null
            }
            game.session.presentation.feedback(player, decision, audience)
        }
        if (decision is MiningRound.Claim)
            rest?.breakRest(player, "objective_action")
    }

    override fun removed(player: Player) =
        player.playSound(
            player,
            Sound.BLOCK_DEEPSLATE_BREAK,
            SoundCategory.BLOCKS,
            1f,
            1f
        )

    @EventHandler(priority = LOWEST)
    fun onReadyClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val current = match ?: return

        if (!current.lobby.isReadyButton(event.currentItem)) return

        event.isCancelled = true
        current.toggleReady(player)
    }

    @EventHandler(priority = LOWEST)
    fun onReadyDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (match?.roster?.member(player.uniqueId)?.state != HUB) return

        if (0 in event.rawSlots)
            event.isCancelled = true
    }

    @EventHandler(priority = LOWEST)
    fun onReadySwap(event: PlayerSwapHandItemsEvent) {
        val current = match ?: return
        if (!current.lobby.isReadyButton(event.mainHandItem)
            && !current.lobby.isReadyButton(event.offHandItem)
        ) return

        event.isCancelled = true
        current.toggleReady(event.player)
    }

    @EventHandler(priority = HIGH, ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player ?: return
        val current = match ?: return

        if (current.inGame(player) && current.state.stage !is Stage.Playing)
            event.isCancelled = true
    }

    @EventHandler(priority = HIGH, ignoreCancelled = true)
    fun onPvp(event: EntityDamageByEntityEvent) {
        val target = event.entity as? Player ?: return
        val attacker = when (val damager = event.damager) {
            is Player -> damager
            is Projectile -> damager.shooter as? Player ?: return
            else -> return
        }
        val current = match ?: return

        if (!current.inGame(target) && !current.inGame(attacker)) return
        if (current.state.cancelPvp(attacker.uniqueId, target.uniqueId))
            event.isCancelled = true
    }

    @EventHandler(priority = HIGH, ignoreCancelled = true)
    fun onBlockPlace(event: BlockPlaceEvent) {
        val current = match ?: return
        if (current.inGame(event.player) && !current.state.waiting)
            event.isCancelled = true
    }

}
