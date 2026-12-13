package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.*
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.paper.api.ActiveGameView

class BattleGameplayListener(private val games: ActiveGameView) : Listener {

    private val match get() = games.events(BattleMatch::class.java)

    @EventHandler(priority = HIGH, ignoreCancelled = true)
    fun onPvp(event: EntityDamageByEntityEvent) {
        val target = event.entity as? Player ?: return
        val attacker = when (val damager = event.damager) {
            is Player -> damager
            is Projectile -> damager.shooter as? Player ?: return
            else -> return
        }
        val current = match ?: return
        if (BattlePlayerPolicy.cancelDamage(
                current.fighter(attacker),
                current.fighter(target)
            )
        ) event.isCancelled = true
    }

    @EventHandler(priority = HIGHEST, ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        if (match?.fighter(event.player) != null)
            event.isCancelled = true
    }

    @EventHandler(priority = HIGHEST, ignoreCancelled = true)
    fun onBlockPlace(event: BlockPlaceEvent) {
        if (match?.fighter(event.player) != null)
            event.isCancelled = true
    }

    @EventHandler(priority = MONITOR)
    fun onDeathResolved(event: ArenaPlayerDeathResolvedEvent) {
        val result = event.result()
        if (result.hasKiller())
            match?.kill(result.killer(), result.victim())
    }

}
