package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeInstance
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Player
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.plugin.Plugin
import org.slf4j.Logger
import java.util.*

internal class AcceleratedTimeAttributeController(
    plugin: Plugin,
    private val logger: Logger
) {

    private val movementSpeedKey = NamespacedKey(plugin, "mutation_accelerated_time_speed")

    private val appliedPlayers = mutableSetOf<UUID>()

    private var appliedAmount: Double = Double.NaN

    fun ensureApplied(targets: Collection<Player>?, amount: Double) {
        if (targets == null) return
        if (amount <= 0.0) {
            clearAll()
            return
        }

        val amountChanged = appliedAmount.isNaN() || appliedAmount.compareTo(amount) != 0
        if (amountChanged) {
            appliedPlayers.mapNotNull(Bukkit::getPlayer).forEach(this::remove)
            appliedPlayers.clear()
            appliedAmount = amount
        }
        val current = HashSet<UUID>()
        targets.filter { it.isOnline }.forEach { player ->
            current.add(player.uniqueId)
            ensureApplied(player, amount)
        }
        (appliedPlayers - current).forEach { playerId ->
            val player = Bukkit.getPlayer(playerId)
            if (player != null) remove(player)
            appliedPlayers.remove(playerId)
        }
    }

    fun clear(player: Player?) {
        if (player == null) return
        remove(player)
        appliedPlayers.remove(player.uniqueId)
    }

    private fun remove(player: Player) {
        val instance = movementSpeedInstance(player) ?: return
        instance.modifiers
                .filter { it.key == movementSpeedKey }
                .forEach(instance::removeModifier)
    }

    private fun movementSpeedInstance(player: Player): AttributeInstance? =
        player.getAttribute(Attribute.MOVEMENT_SPEED)

    fun clearAll() {
        appliedPlayers
                .mapNotNull(Bukkit::getPlayer)
                .forEach(this::remove)
        appliedPlayers.clear()
        appliedAmount = Double.NaN
    }

    private fun ensureApplied(player: Player, amount: Double) {
        val instance = movementSpeedInstance(player) ?: return
        val previous = instance.modifiers.find { it.key == movementSpeedKey }
        if (previous == null
            || previous.amount.compareTo(amount) != 0
            || previous.operation != AttributeModifier.Operation.ADD_NUMBER
        ) {
            if (previous != null)
                instance.removeModifier(previous)

            fun applySpeed() =
                instance.addModifier(
                    AttributeModifier(
                        movementSpeedKey,
                        amount,
                        AttributeModifier.Operation.ADD_NUMBER,
                        EquipmentSlotGroup.ANY
                    )
                )

            try {
                applySpeed()
            } catch (_: IllegalArgumentException) {
                remove(player)
                applySpeed()
            } catch (t: Throwable) {
                logger.warn(
                    "[Mutation] Failed to add accelerated-time speed modifier for {}: {}",
                    player.name,
                    t.message,
                )
                return
            }
        }
        appliedPlayers.add(player.uniqueId)
    }

}
