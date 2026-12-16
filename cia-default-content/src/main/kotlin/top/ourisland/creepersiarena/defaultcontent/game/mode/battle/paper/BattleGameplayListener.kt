package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper

import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.HIGH
import org.bukkit.event.EventPriority.HIGHEST
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattlePlayerPolicy
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleState
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.Fighter
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.game.api.player.RosterView

internal class BattleGameplayListener(private val games: ActiveRoster) : Listener {

    private val match get() = games.current()?.takeIf { it.mode is BattleState }

    private fun RosterView<*>.fighter(player: Player): Fighter? {
        val member = member(player.uniqueId) ?: return null
        if (member.state != PlayerState.IN_GAME || member.participation == null) return null
        return Fighter(player.uniqueId, member.team)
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
        if (
            BattlePlayerPolicy.cancelDamage(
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

}
