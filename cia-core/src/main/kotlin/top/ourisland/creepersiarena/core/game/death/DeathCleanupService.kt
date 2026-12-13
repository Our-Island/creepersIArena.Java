package top.ourisland.creepersiarena.core.game.death

import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore

class DeathCleanupService(
    private val log: Logger,
    private val store: PlayerSessionStore,
    private val attributions: DamageAttributionStore,
    private val registry: DeathResolutionRegistry,
    private val abilities: IAbilityGate,
) {

    fun cleanupAfterDeath(player: Player) {
        player.resetAfterDeath()
        store.get(player)?.respawnSecondsRemaining(0)
        attributions.clear(player.uniqueId)
        notifyParticipants(player)
    }

    internal fun notifyParticipants(player: Player) {
        val enabled = abilities.isEnabled(
            CoreAbilities.DEATH_CLEANUP_PARTICIPANTS,
            player,
            "death_cleanup_participants",
        )
        if (!enabled) return

        for (entry in registry.cleanupParticipants()) {
            try {
                val participant = entry.value()
                val ability = participant.abilityId()
                if (ability != null &&
                    !abilities.isEnabled(ability, player, "death_cleanup_participant")
                ) continue
                participant.cleanupAfterDeath(player)
            } catch (failure: Throwable) {
                log.warn(
                    "[Death] cleanup participant failed: owner={} player={} err={}",
                    entry.owner(),
                    player.name,
                    failure.message,
                    failure,
                )
            }
        }
    }

    private fun Player.resetAfterDeath() {
        inventory.clear()
        activePotionEffects.forEach { removePotionEffect(it.type) }
        exp = 0f
        level = 0
        foodLevel = 20
        saturation = 5f
        fireTicks = 0
        freezeTicks = 0
        absorptionAmount = 0.0
        resetAttribute("max_health", 20.0)
        resetAttribute("max_absorption", 0.0)
        resetAttribute("knockback_resistance", 0.0)
    }

    private fun Player.resetAttribute(path: String, value: Double) {
        val attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(path)) ?: return
        getAttribute(attribute)?.baseValue = value
    }

}
