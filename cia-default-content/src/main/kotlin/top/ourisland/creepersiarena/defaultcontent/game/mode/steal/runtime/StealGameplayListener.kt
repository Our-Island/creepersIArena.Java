package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime

import org.bukkit.Sound
import org.bukkit.SoundCategory
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.*
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState.HUB
import top.ourisland.creepersiarena.api.game.player.PlayerState.IN_GAME
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime.mining.StealMiningListener
import top.ourisland.creepersiarena.paper.api.ActiveGameView

internal class StealGameplayListener(
    private val games: ActiveGameView,
    private val sessions: PlayerSessionStore,
    private val rest: IRestStateService?
) : StealMiningListener<StealMatch.View>() {

    private val match
        get() = games.events(StealMatch::class.java)

    private val Player.inGame
        get() = sessions.get(this)?.state() == IN_GAME

    @EventHandler(priority = LOWEST)
    fun onReadyInteract(event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND || event.action == Action.PHYSICAL) return
        val current = match ?: return

        if (current.lobby.isReadyButton(event.item)) {
            event.isCancelled = true
            current.lobby.toggleReady(event.player, current.session)
            return
        }

        if (event.action != Action.LEFT_CLICK_BLOCK) return
        if (current.view.state.stage !is Stage.Playing) return

        val block = event.clickedBlock ?: return
        if (!isOre(block) || !current.arena.isRedstoneTarget(block)) return

        event.isCancelled = true
        mine(current.view, event.player, block)
    }

    override fun activeGame(player: Player) =
        match?.view?.takeIf { player.inGame }

    override fun target(game: StealMatch.View, block: Block) =
        game.state.stage is Stage.Playing
                && game.match.arena.isRedstoneTarget(block)

    override fun round(game: StealMatch.View) =
        game.mining

    override fun feedback(
        game: StealMatch.View,
        player: Player,
        decision: MiningRound.Decision
    ) {
        game.match.feedback(player, decision)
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
        current.lobby.toggleReady(player, current.session)
    }

    @EventHandler(priority = LOWEST)
    fun onReadyDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (match == null || sessions.get(player)?.state() != HUB) return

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
        current.lobby.toggleReady(event.player, current.session)
    }

    @EventHandler(priority = HIGH, ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player ?: return
        val current = match ?: return

        if (player.inGame && current.state.stage !is Stage.Playing)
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

        if (!target.inGame && !attacker.inGame) return
        if (current.state.cancelPvp(attacker.uniqueId, target.uniqueId))
            event.isCancelled = true
    }

    @EventHandler(priority = HIGH, ignoreCancelled = true)
    fun onBlockPlace(event: BlockPlaceEvent) {
        val current = match ?: return
        if (event.player.inGame && !current.state.waiting)
            event.isCancelled = true
    }

    @EventHandler(priority = MONITOR)
    fun onDeathResolved(event: ArenaPlayerDeathResolvedEvent) {
        val current = match ?: return
        val victim = event.result().victim()
        if (victim.inGame)
            current.death(victim)
    }

}
