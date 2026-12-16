package top.ourisland.creepersiarena.defaultcontent.job.utils

import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Vector
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.paper.api.EntityStateUtils

internal abstract class CombatSkill : ISkillDefinition {

    @Volatile
    internal var sessions: ActiveRoster? = null

    protected fun rayOtherPlayer(
        source: Player,
        range: Double,
        maxDistanceFromRay: Double
    ): Player? {
        val origin = source.eyeLocation.toVector()
        val direction = source.eyeLocation.direction.normalize()

        return nearbyOtherPlayers(source, range + 2.0)
                .asSequence()
                .filter { it.location.distanceSquared(source.location) <= range * range }
                .filter {
                    distanceToRay(
                        origin,
                        direction,
                        it.eyeLocation.toVector()
                    ) <= maxDistanceFromRay
                }
                .minByOrNull { it.location.distanceSquared(source.location) }
    }

    protected fun nearbyOtherPlayers(source: Player, radius: Double): List<Player> =
        source.getNearbyEntities(radius, radius, radius)
                .filterIsInstance<Player>()
                .filter { isEnemy(source, it) }

    private fun isEnemy(source: Player, other: Player): Boolean {
        if (other == source) return false
        val roster = sessions?.current() ?: return false
        val sourceSession = roster.member(source.uniqueId) ?: return false
        val targetSession = roster.member(other.uniqueId) ?: return false
        if (sourceSession.state != PlayerState.IN_GAME || targetSession.state != PlayerState.IN_GAME) {
            return false
        }

        val sourceTeam = sourceSession.team
        val targetTeam = targetSession.team
        return sourceTeam == null || sourceTeam != targetTeam
    }

    protected fun damage(source: Player, target: Player, amount: Double, causeId: DeathCauseId) {
        if (!isEnemy(source, target)) return
        BuiltinDamageAttributionMarker.markNextDamage(target, source, causeId, id())
        try {
            target.damage(amount, source)
        } finally {
            BuiltinDamageAttributionMarker.clearNextDamage(target)
        }
    }

    protected fun glow(player: Player, ticks: Int) {
        EntityStateUtils.applyHiddenEffect(player, PotionEffectType.GLOWING, ticks)
    }

    private fun distanceToRay(
        origin: Vector,
        direction: Vector,
        point: Vector
    ): Double {
        val relative = point.clone().subtract(origin)
        val t = maxOf(0.0, relative.dot(direction))
        val closest = origin.clone().add(direction.clone().multiply(t))
        return closest.distance(point)
    }

}

internal fun Player.safeForwardBlink(maxDistance: Double): Location {
    val direction = location.direction.setY(0).normalize()
    val base = location

    var distance = maxDistance
    while (distance >= 0.5) {
        val feet = base.clone().add(direction.clone().multiply(distance))
        feet.y = base.y
        if (isStandable(world, feet)) {
            return feet.add(0.0, 0.05, 0.0)
        }
        distance -= 0.5
    }

    return base.clone()
}

private fun isStandable(world: World, feet: Location): Boolean {
    val feetBlock = world.getBlockAt(feet)
    val headBlock = world.getBlockAt(feet.clone().add(0.0, 1.0, 0.0))
    val belowBlock = world.getBlockAt(feet.clone().add(0.0, -1.0, 0.0))
    return feetBlock.isPassable && headBlock.isPassable && belowBlock.type.isSolid
}
