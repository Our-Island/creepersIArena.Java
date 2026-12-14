package top.ourisland.creepersiarena.defaultcontent.job.listener;

import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import top.ourisland.creepersiarena.api.ability.CoreAbilities;
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent;
import top.ourisland.creepersiarena.game.api.player.ActiveRoster;
import top.ourisland.creepersiarena.game.api.player.RosterView;
import top.ourisland.creepersiarena.api.job.JobId;
import top.ourisland.creepersiarena.api.skill.SkillId;
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore;
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds;
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds;
import top.ourisland.creepersiarena.defaultcontent.game.death.BuiltinDamageAttributionMarker;
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinKeys;
import top.ourisland.creepersiarena.game.api.PlayerState;
import top.ourisland.creepersiarena.paper.api.EntityStateUtils;
import top.ourisland.creepersiarena.paper.api.SkillTicks;

import java.util.UUID;

public final class SkillImplementationListener implements Listener {

    private static final String TAG_CREEPER_FIREWORK = "cia_skill3_fw";
    private static final String TAG_CREEPER_FIREWORK_OWNER = "cia_skill3_owner:";

    private final ActiveRoster sessions;
    private final ISkillStateStore skillState;
    private final SkillTicks tickTask;

    public SkillImplementationListener(
            ActiveRoster sessions,
            ISkillStateStore skillState,
            SkillTicks tickTask
    ) {
        this.sessions = sessions;
        this.skillState = skillState;
        this.tickTask = tickTask;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreeperExplosionDamage(EntityDamageByEntityEvent e) {
        var roster = enabledRoster(null);
        if (roster == null) return;
        if (!(e.getDamager() instanceof Creeper c)) return;
        if (!c.getScoreboardTags().contains("cia_skill_creeper_boom")) return;

        if (!(e.getEntity() instanceof Player)) {
            e.setCancelled(true);
        }
    }

    private RosterView<?> enabledRoster(Player player) {
        var roster = sessions.current();
        if (roster == null) return null;
        var member = player == null ? null : roster.member(player.getUniqueId());
        return roster.enabled(member, CoreAbilities.SKILL_RUNTIME) ? roster : null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreeperFireworkDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Firework fw)) return;
        if (!(e.getEntity() instanceof Player victim)) return;
        var roster = enabledRoster(victim);
        if (roster == null) return;

        if (!fw.getScoreboardTags().contains(TAG_CREEPER_FIREWORK)) return;

        UUID owner = null;
        for (String tag : fw.getScoreboardTags()) {
            if (tag.startsWith(TAG_CREEPER_FIREWORK_OWNER)) {
                String s = tag.substring(TAG_CREEPER_FIREWORK_OWNER.length());
                try {
                    owner = UUID.fromString(s);
                } catch (IllegalArgumentException _) {
                }
                break;
            }
        }
        if (owner == null) return;

        if (victim.getUniqueId().equals(owner)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof AbstractArrow arrow)) return;
        if (!(e.getEntity() instanceof Player victim)) return;
        if (!(arrow.getShooter() instanceof Player owner)) return;
        var roster = enabledRoster(owner);
        if (roster == null) return;
        if (owner.equals(victim)) return;

        var source = BuiltinDamageAttributionMarker.readEntitySource(arrow)
                .map(BuiltinDamageAttributionMarker.MarkedDamageSource::sourceSkillId)
                .orElse(null);
        if (source == null || !DefaultJobIds.MOISON.equals(ownerSessionJob(roster, owner))) return;

        long now = tickTask.nowTick();
        reduceCooldown(owner, DefaultSkillIds.MOISON_BLOWGUN, now, 40L);
        reduceCooldown(owner, DefaultSkillIds.MOISON_VOLLEY, now, 40L);

        if (arrow.getPersistentDataContainer().has(BuiltinKeys.key("moison_spectral"), PersistentDataType.BYTE)) {
            EntityStateUtils.applyHiddenEffect(victim, PotionEffectType.GLOWING, 20);
        }
    }

    private JobId ownerSessionJob(RosterView<?> roster, Player owner) {
        var session = roster.member(owner.getUniqueId());
        return session == null ? null : session.getJob();
    }

    private void reduceCooldown(Player owner, SkillId skillId, long now, long ticks) {
        long end = skillState.cooldownEndsAtTick(owner.getUniqueId(), skillId);
        if (end <= now) return;
        skillState.cooldownEndsAtTick(owner.getUniqueId(), skillId, Math.max(now, end - ticks));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMeleeDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player attacker)) return;
        if (!(e.getEntity() instanceof Player victim)) return;
        var roster = enabledRoster(attacker);
        if (roster == null) return;

        var attackerSession = roster.member(attacker.getUniqueId());
        var victimSession = roster.member(victim.getUniqueId());
        if (attackerSession == null || victimSession == null) return;
        if (attackerSession.getState() != PlayerState.IN_GAME || victimSession.getState() != PlayerState.IN_GAME) return;

        var jobId = attackerSession.getJob();
        if (DefaultJobIds.BLOODLINE.equals(jobId)) {
            EntityStateUtils.applyHiddenEffect(attacker, PotionEffectType.SPEED, 20);
        } else if (DefaultJobIds.GOLEM.equals(jobId)) {
            attacker.getPersistentDataContainer().set(
                    BuiltinKeys.key("golem_last_target"),
                    PersistentDataType.STRING,
                    victim.getUniqueId().toString()
            );
        } else if (DefaultJobIds.YSAHAN.equals(jobId)) {
            EntityStateUtils.applyHiddenEffect(attacker, PotionEffectType.GLOWING, 20);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResolvedDeath(ArenaPlayerDeathResolvedEvent event) {
        var killer = event.result().killer();
        if (killer == null) return;
        var roster = enabledRoster(killer);
        if (roster == null) return;
        var session = roster.member(killer.getUniqueId());
        if (session == null || session.getJob() == null) return;
        if (!DefaultJobIds.YSAHAN.equals(session.getJob())) return;

        EntityStateUtils.extendTimedIfActive(
                killer.getPersistentDataContainer(),
                BuiltinKeys.key("ysahan_whale_until"),
                6000L
        );
    }

}
