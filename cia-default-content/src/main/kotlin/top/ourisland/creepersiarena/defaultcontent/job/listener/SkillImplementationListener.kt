package top.ourisland.creepersiarena.defaultcontent.job.listener

import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Creeper
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.game.api.player.RosterView
import top.ourisland.creepersiarena.paper.api.EntityStateUtils
import top.ourisland.creepersiarena.paper.api.SkillTicks
import java.util.*

internal class SkillImplementationListener(
    private val sessions: ActiveRoster,
    private val skillState: ISkillStateStore,
    private val tickTask: SkillTicks,
) : Listener {

    @EventHandler(ignoreCancelled = true)
    fun onCreeperExplosionDamage(e: EntityDamageByEntityEvent) {
        val roster = enabledRoster(null) ?: return
        val c = e.damager as? Creeper ?: return
        if ("cia_skill_creeper_boom" !in c.scoreboardTags) return

        if (e.entity !is Player) {
            e.isCancelled = true
        }
    }

    private fun enabledRoster(player: Player?): RosterView<*>? {
        val roster = sessions.current() ?: return null
        val member = player?.let { roster.member(it.uniqueId) }
        return when {
            roster.enabled(member, CoreAbilities.SKILL_RUNTIME) -> roster
            else -> null
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onCreeperFireworkDamage(e: EntityDamageByEntityEvent) {
        val fw = e.damager as? Firework ?: return
        val victim = e.entity as? Player ?: return
        val roster = enabledRoster(victim) ?: return

        if (TAG_CREEPER_FIREWORK !in fw.scoreboardTags) return

        val raw = fw.scoreboardTags.firstOrNull {
            it.startsWith(TAG_CREEPER_FIREWORK_OWNER)
        } ?: return
        val owner = try {
            UUID.fromString(raw.removePrefix(TAG_CREEPER_FIREWORK_OWNER))
        } catch (_: IllegalArgumentException) {
            return
        }

        if (victim.uniqueId == owner)
            e.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onProjectileDamage(e: EntityDamageByEntityEvent) {
        val arrow = e.damager as? AbstractArrow ?: return
        val victim = e.entity as? Player ?: return
        val owner = arrow.shooter as? Player ?: return
        val roster = enabledRoster(owner) ?: return

        if (owner == victim)
            return

        val source = BuiltinDamageAttributionMarker.readEntitySource(arrow)?.sourceSkillId
        if (source == null || roster.member(owner.uniqueId)?.job != DefaultJobIds.MOISON)
            return

        val now = tickTask.nowTick()
        reduceCooldown(owner, DefaultSkillIds.MOISON_BLOWGUN, now, 40L)
        reduceCooldown(owner, DefaultSkillIds.MOISON_VOLLEY, now, 40L)

        if (
            arrow.persistentDataContainer.has(
                builtinKey("moison_spectral"),
                PersistentDataType.BYTE,
            )
        ) {
            EntityStateUtils.applyHiddenEffect(
                victim,
                PotionEffectType.GLOWING,
                20
            )
        }
    }

    private fun reduceCooldown(
        owner: Player,
        skillId: SkillId,
        now: Long,
        ticks: Long
    ) {
        val end = skillState.cooldownEndsAtTick(owner.uniqueId, skillId)
        if (end <= now)
            return
        skillState.cooldownEndsAtTick(
            owner.uniqueId,
            skillId,
            maxOf(now, end - ticks),
        )
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onMeleeDamage(e: EntityDamageByEntityEvent) {
        val attacker = e.damager as? Player ?: return
        val victim = e.entity as? Player ?: return
        val roster = enabledRoster(attacker) ?: return
        val attackerSession = roster.member(attacker.uniqueId)
        val victimSession = roster.member(victim.uniqueId)
        if (attackerSession == null || victimSession == null) return
        if (attackerSession.state != PlayerState.IN_GAME || victimSession.state != PlayerState.IN_GAME) return
        when (attackerSession.job) {
            DefaultJobIds.BLOODLINE -> EntityStateUtils.applyHiddenEffect(
                attacker,
                PotionEffectType.SPEED,
                20
            )

            DefaultJobIds.GOLEM -> attacker.persistentDataContainer.set(
                builtinKey("golem_last_target"),
                PersistentDataType.STRING,
                victim.uniqueId.toString()
            )

            DefaultJobIds.YSAHAN -> EntityStateUtils.applyHiddenEffect(
                attacker,
                PotionEffectType.GLOWING,
                20
            )
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onResolvedDeath(event: ArenaPlayerDeathResolvedEvent) {
        val killer = event.result.killer ?: return
        if (enabledRoster(killer)?.member(killer.uniqueId)?.job != DefaultJobIds.YSAHAN) return
        EntityStateUtils.extendTimedIfActive(
            killer.persistentDataContainer,
            builtinKey("ysahan_whale_until"),
            6000L,
        )
    }

    companion object {

        private const val TAG_CREEPER_FIREWORK = "cia_skill3_fw"

        private const val TAG_CREEPER_FIREWORK_OWNER = "cia_skill3_owner:"

    }

}
