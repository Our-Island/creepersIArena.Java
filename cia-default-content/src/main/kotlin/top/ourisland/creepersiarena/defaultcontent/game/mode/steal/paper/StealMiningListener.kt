package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.MiningRound
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.Ore

abstract class StealMiningListener<T : Any> : Listener {

    protected abstract fun activeGame(player: Player): T?

    protected abstract fun target(game: T, block: Block): Boolean

    protected abstract fun round(game: T): MiningRound?

    protected abstract fun feedback(
        game: T,
        player: Player,
        decision: MiningRound.Decision
    )

    protected abstract fun removed(player: Player)

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        val game = activeGame(event.player) ?: return
        event.isCancelled = true
        val block = event.block
        if (!target(game, block) || !isOre(block)) return

        event.isDropItems = false
        event.expToDrop = 0
        mine(game, event.player, block)
    }

    protected fun isOre(block: Block): Boolean =
        block.type == Material.REDSTONE_ORE
                || block.type == Material.DEEPSLATE_REDSTONE_ORE

    protected fun mine(game: T, player: Player, block: Block) {
        val round = round(game) ?: return
        val miner = round.miner(player.uniqueId) ?: return
        val ore = Ore(block.world.uid, block.x, block.y, block.z)
        val decision = round.claim(miner, ore)
        if (decision !is MiningRound.Claim) {
            feedback(game, player, decision)
            return
        }

        decision.use {
            try {
                feedback(game, player, decision)
                block.setType(Material.AIR, false)
                check(block.type == Material.AIR) { "Could not remove $ore" }
            } catch (failure: Throwable) {
                decision.failed()
                throw failure
            }
            removed(player)
        }
    }

}
