package top.ourisland.creepersiarena.defaultcontent.game.mode.battle

import org.bukkit.SoundCategory
import org.bukkit.attribute.Attribute.MAX_HEALTH
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.MONITOR
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType.INSTANT_HEALTH
import org.bukkit.potion.PotionEffectType.RESISTANCE
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.api.game.player.PlayerSession
import top.ourisland.creepersiarena.api.game.player.PlayerState.IN_GAME
import top.ourisland.creepersiarena.api.game.player.PlayerState.RESPAWN
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_RECOVERY
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_VISUALS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilityChecks.enabled
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.BattleRespawnConfig.*
import top.ourisland.creepersiarena.paper.api.ActiveGameView
import top.ourisland.creepersiarena.paper.api.AttributeUtils
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.Task

internal class BattleRespawn(val session: PlayerSession) {

    @Volatile
    var task: Task? = null
    var recovery: RecoveryConfig? = null

    fun finish(player: Player, removeResistance: Boolean) {
        task?.close()
        restore(player, removeResistance)
    }

    fun restore(player: Player, removeResistance: Boolean) {
        val config = recovery
            ?: return
        if (!player.isOnline)
            return

        AttributeUtils.setBaseValue(
            player,
            config.fullHealth,
            MAX_HEALTH
        )
        val max = player.maxHealthLimit(config.fullHealth)
        if (player.health < max)
            player.health = max
        if (removeResistance)
            player.removePotionEffect(RESISTANCE)
    }

}

private fun Player.maxHealthLimit(fallback: Double) =
    AttributeUtils.baseValue(this, MAX_HEALTH)
            ?.coerceAtLeast(1.0) ?: fallback

internal class BattleRespawnEffectsListener(
    private val tasks: PaperTasks,
    private val games: ActiveGameView,
    private val abilities: IAbilityGate
) : Listener {

    private val match get() = games.events(BattleMatch::class.java)

    private fun BattleMatch.allows(player: Player, id: AbilityId) =
        enabled(
            runtime,
            session,
            player,
            id,
            null,
            id.path().value()
        )

    @EventHandler(priority = MONITOR)
    fun onDeathResolved(event: ArenaPlayerDeathResolvedEvent) {
        val current = match
            ?: return

        val player = event.result().victim()
        if (current.fighter(player) == null)
            return

        if (!current.allows(player, BATTLE_RESPAWN_RECOVERY)
            && !current.allows(player, BATTLE_RESPAWN_VISUALS)
        ) return

        val session = current.runtime.sessionStore().get(player)
            ?: return

        current.respawns.put(player.uniqueId, BattleRespawn(session))?.task?.close()
    }

    @EventHandler(priority = MONITOR)
    fun onRespawn(event: PlayerRespawnEvent) = respawn(event.player)

    fun respawn(player: Player) {
        val current = match ?: return
        val id = player.uniqueId
        val pending = current.respawns[id] ?: return
        if (pending.task != null) return
        val delayed = tasks.later(
            player,
            { owner, _ -> start(current, owner, pending) },
            null,
            1
        )

        pending.task = delayed
        delayed.completion().whenComplete { _, _ ->
            if (pending.task === delayed) current.respawns.remove(id, pending)
        }
    }

    private fun BattleMatch.owns(player: Player, pending: BattleRespawn) =
        this === match
                && respawns[player.uniqueId] === pending
                && runtime.sessionStore().get(player) === pending.session
                && player.isOnline

    private fun start(
        current: BattleMatch,
        player: Player,
        pending: BattleRespawn
    ) {
        val id = player.uniqueId
        if (!current.owns(player, pending) || id !in current.session.players()) return
        if (pending.session.state() != RESPAWN) return
        val recover = current.allows(player, BATTLE_RESPAWN_RECOVERY)
        val visuals = current.allows(player, BATTLE_RESPAWN_VISUALS)
        if (!recover && !visuals) return

        val recovery = RecoveryConfig.fromSection(
            abilities.config(BATTLE_RESPAWN_RECOVERY).settingsSection()
        )
        val sounds = VisualConfig.fromSection(
            abilities.config(BATTLE_RESPAWN_VISUALS).settingsSection()
        )

        if (recover) {
            pending.recovery = recovery
            pending.restore(player, true)
        }
        if (visuals)
            player.play(sounds.startSound)
        if (recover)
            player.limitHealth(recovery.startHealth)

        val duration = current.config.respawnTimeSeconds.coerceAtLeast(1) * 20
        var elapsed = 0
        val task = tasks.repeating(player, { owner, scheduled ->
            if (!current.owns(owner, pending)) {
                scheduled.close()
                return@repeating
            }

            val healing = current.allows(owner, BATTLE_RESPAWN_RECOVERY)
            val audible = current.allows(owner, BATTLE_RESPAWN_VISUALS)
            val state = pending.session.state()
            if (state != RESPAWN
                || id !in current.session.players()
                || !healing && !audible
            ) {
                pending.finish(owner, state != IN_GAME)
                return@repeating
            }

            elapsed++
            if (audible)
                owner.play(sounds.ambientSound)
            if (elapsed % 20 == 0) {
                if (healing)
                    owner.recover(elapsed / 20, recovery)
                if (audible)
                    owner.play(sounds.stepSound)
            }
            if (pending.session.respawnSecondsRemaining() <= 0 || elapsed >= duration)
                pending.finish(owner, false)
        }, null, 1, 1)
        pending.task = task
        task.completion()
                .whenComplete { _, _ -> current.respawns.remove(id, pending) }
    }

    private fun Player.limitHealth(limit: Double) {
        AttributeUtils.setBaseValue(
            this,
            limit,
            MAX_HEALTH
        )
        health = minOf(
            maxHealthLimit(limit),
            health.coerceIn(1.0, limit)
        )
    }

    private fun Player.recover(seconds: Int, config: RecoveryConfig) {
        val limit = config.startHealth + seconds * config.healthStepPerSecond
        limitHealth(minOf(config.fullHealth, limit))
        if (config.resistanceDurationTicks > 0) {
            addPotionEffect(
                PotionEffect(
                    RESISTANCE,
                    config.resistanceDurationTicks,
                    config.resistanceAmplifier,
                    true,
                    false,
                    false
                )
            )
        }
        if (config.healAmplifier >= 0)
            addPotionEffect(
                PotionEffect(
                    INSTANT_HEALTH,
                    1,
                    config.healAmplifier,
                    true,
                    false,
                    false
                )
            )
    }

    private fun Player.play(sound: SoundConfig) {
        try {
            playSound(
                location,
                sound.sound,
                SoundCategory.PLAYERS,
                sound.volume,
                sound.pitch
            )
        } catch (_: IllegalArgumentException) {
        }
    }

}
