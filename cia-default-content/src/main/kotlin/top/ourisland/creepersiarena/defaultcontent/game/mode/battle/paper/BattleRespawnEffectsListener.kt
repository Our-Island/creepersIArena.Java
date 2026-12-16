package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper

import org.bukkit.SoundCategory
import org.bukkit.attribute.Attribute.MAX_HEALTH
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.MONITOR
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType.INSTANT_HEALTH
import org.bukkit.potion.PotionEffectType.RESISTANCE
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_RECOVERY
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.BATTLE_RESPAWN_VISUALS
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.rules.BattleState
import top.ourisland.creepersiarena.game.api.GameSessionId
import top.ourisland.creepersiarena.game.api.Participation
import top.ourisland.creepersiarena.game.api.PlayerState.IN_GAME
import top.ourisland.creepersiarena.game.api.PlayerState.RESPAWN
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.paper.api.*
import java.lang.ref.WeakReference
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

private class BattleRespawn(
    val session: GameSessionId,
    val participant: Participation,
    player: Player,
) {

    val owner = WeakReference(player)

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
    private val games: ActiveRoster,
    private val abilities: IAbilityGate
) : Listener {

    private val respawns = ConcurrentHashMap<UUID, BattleRespawn>()

    fun clear(session: GameSessionId): CompletableFuture<Void> {
        val work = respawns.entries.mapNotNull { (id, pending) ->
            if (pending.session != session || !respawns.remove(id, pending)) return@mapNotNull null
            val active = pending.task ?: return@mapNotNull null
            active.close()
            val owner = pending.owner.get() ?: return@mapNotNull null
            val task = tasks.later(
                owner,
                { player, _ -> pending.restore(player, true) },
                null,
                1
            )
            task.completion().thenAccept {
                check(it == TaskResult.COMPLETED || it == TaskResult.RETIRED) {
                    "Battle recovery cleanup for $id ended with $it"
                }
            }.toCompletableFuture()
        }
        return CompletableFuture.allOf(*work.toTypedArray())
    }

    @EventHandler(priority = MONITOR)
    fun onDeathResolved(event: ArenaPlayerDeathResolvedEvent) {
        val roster = games.current() ?: return
        if (roster.mode !is BattleState) return
        val player = event.result.victim
        val member = roster.member(player.uniqueId) ?: return
        val token = member.participation ?: return
        if (member.state != IN_GAME && member.state != RESPAWN) return
        if (!roster.enabled(member, BATTLE_RESPAWN_RECOVERY)
            && !roster.enabled(member, BATTLE_RESPAWN_VISUALS)
        ) return
        val pending = BattleRespawn(roster.session(), token, player)
        respawns.put(player.uniqueId, pending)?.finish(player, true)
        if (member.state == RESPAWN) respawn(player)
    }

    @EventHandler(priority = MONITOR)
    fun onRespawn(event: PlayerRespawnEvent) =
        respawn(event.player)

    @EventHandler(priority = MONITOR)
    fun onObservedRespawn(event: ObservedRespawnEvent) =
        respawn(event.player)

    @EventHandler(priority = MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        val player = event.player
        val id = player.uniqueId
        val pending = respawns[id] ?: return
        if (pending.owner.get() === player && respawns.remove(id, pending))
            pending.finish(player, true)
    }

    fun respawn(player: Player) {
        val id = player.uniqueId
        val pending = respawns[id] ?: return
        if (pending.owner.get() !== player || pending.task != null) return

        var elapsed = 0
        var duration = 0
        lateinit var recovery: RecoveryConfig
        lateinit var sounds: VisualConfig
        val task = tasks.repeating(
            player,
            { owner, scheduled ->
                if (respawns[id] !== pending) {
                    scheduled.close()
                    return@repeating
                }

                val roster = games.current()
                val member = roster?.member(id)
                if (roster == null
                    || roster.session() != pending.session
                    || member == null
                    || member.participation != pending.participant
                ) {
                    pending.finish(owner, true)
                    return@repeating
                }

                if (duration == 0 && member.state == IN_GAME && member.dead) return@repeating
                if (member.state != RESPAWN) {
                    pending.finish(owner, member.state != IN_GAME)
                    return@repeating
                }

                val healing = roster.enabled(member, BATTLE_RESPAWN_RECOVERY)
                val audible = roster.enabled(member, BATTLE_RESPAWN_VISUALS)
                if (!healing && !audible) {
                    pending.finish(owner, true)
                    return@repeating
                }

                if (duration == 0) {
                    recovery = RecoveryConfig.fromSection(
                        abilities.config(BATTLE_RESPAWN_RECOVERY).settingsSection()
                    )
                    sounds = VisualConfig.fromSection(
                        abilities.config(BATTLE_RESPAWN_VISUALS).settingsSection()
                    )
                    duration = (member.respawn?.seconds ?: 1).coerceAtLeast(1) * 20
                    if (healing) {
                        pending.recovery = recovery
                        pending.restore(owner, true)
                    }
                    if (audible)
                        owner.play(sounds.startSound)
                    if (healing)
                        owner.limitHealth(recovery.startHealth)
                    return@repeating
                }

                elapsed++
                if (audible)
                    owner.play(sounds.ambientSound)
                if (elapsed % 20 == 0) {
                    if (healing) {
                        pending.recovery = recovery
                        owner.recover(elapsed / 20, recovery)
                    }
                    if (audible)
                        owner.play(sounds.stepSound)
                }
                if ((member.respawn?.seconds ?: 0) <= 0 || elapsed >= duration)
                    pending.finish(owner, false)
            },
            null,
            1,
            1
        )
        pending.task = task
        task.completion().whenComplete { _, _ -> respawns.remove(id, pending) }
        if (respawns[id] !== pending)
            task.close()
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
