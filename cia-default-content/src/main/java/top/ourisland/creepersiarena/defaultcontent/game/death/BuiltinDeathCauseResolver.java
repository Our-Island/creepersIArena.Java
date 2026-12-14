package top.ourisland.creepersiarena.defaultcontent.game.death;

import org.bukkit.Bukkit;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import top.ourisland.creepersiarena.api.game.death.DeathAttribution;
import top.ourisland.creepersiarena.api.game.death.DeathCauseId;
import top.ourisland.creepersiarena.api.game.death.IDeathCauseResolver;
import top.ourisland.creepersiarena.game.api.player.ActiveRoster;
import top.ourisland.creepersiarena.api.job.JobId;
import top.ourisland.creepersiarena.api.skill.SkillId;
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds;
import top.ourisland.creepersiarena.defaultcontent.DefaultJobIds;
import top.ourisland.creepersiarena.defaultcontent.DefaultSkillIds;
import top.ourisland.creepersiarena.game.api.PlayerState;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import org.jspecify.annotations.NonNull;

public final class BuiltinDeathCauseResolver implements IDeathCauseResolver {

    private final ActiveRoster sessions;
    private final LongSupplier currentTickSupplier;

    public BuiltinDeathCauseResolver(
            @NonNull ActiveRoster sessions,
            @NonNull LongSupplier currentTickSupplier
    ) {
        Objects.requireNonNull(sessions, "sessions is marked non-null but is null");
        Objects.requireNonNull(
                currentTickSupplier,
                "currentTickSupplier is marked non-null but is null"
        );
        this.sessions = sessions;
        this.currentTickSupplier = currentTickSupplier;
    }

    @Override
    public Optional<DeathAttribution> resolveDamage(
            EntityDamageEvent event,
            Player victim
    ) {
        var nextDamage = BuiltinDamageAttributionMarker.consumeNextDamage(victim)
                .filter(marked -> isDefaultContentCause(marked.causeId()))
                .map(marked -> attribution(
                        marked.causeId(),
                        marked.ownerId(),
                        victim,
                        marked.sourceSkillId(),
                        event.getCause()
                ));
        if (nextDamage.isPresent()) {
            return nextDamage;
        }

        if (event instanceof EntityDamageByEntityEvent byEntityEvent) {
            return resolveByEntityDamage(byEntityEvent, victim);
        }

        return Optional.empty();
    }

    @Override
    public Optional<DeathCauseId> resolveDeath(
            PlayerDeathEvent event,
            Player victim,
            DeathAttribution lastAttribution
    ) {
        if (lastAttribution == null || !isDefaultContentCause(lastAttribution.causeId())) {
            return Optional.empty();
        }
        return Optional.of(adjustCauseForVictim(
                lastAttribution.causeId(),
                lastAttribution.attackerId(),
                victim
        ));
    }

    private boolean isDefaultContentCause(DeathCauseId causeId) {
        if (causeId == null || !DefaultContentIds.NAMESPACE.equals(causeId.namespace())) {
            return false;
        }

        var value = causeId.path();
        return value.startsWith("skill/creeper/")
                || value.startsWith("skill/moison/")
                || value.startsWith("skill/avenger/")
                || value.startsWith("skill/bloodline/")
                || value.startsWith("skill/golem/")
                || value.startsWith("skill/wolong/")
                || value.startsWith("skill/ysahan/");
    }

    private DeathCauseId adjustCauseForVictim(
            DeathCauseId causeId,
            UUID attackerId,
            Player victim
    ) {
        if (!DefaultContentDeathCauses.isCreeperExplosion(causeId)) {
            return causeId;
        }

        if (attackerId == null) {
            return DefaultContentDeathCauses.creeperExplosionEnemy();
        }
        if (attackerId.equals(victim.getUniqueId())) {
            return DefaultContentDeathCauses.creeperExplosionSelf();
        }
        if (isFriendly(attackerId, victim)) {
            return DefaultContentDeathCauses.creeperExplosionFriendly();
        }
        return DefaultContentDeathCauses.creeperExplosionEnemy();
    }

    private boolean isFriendly(UUID attackerId, Player victim) {
        var attacker = Bukkit.getPlayer(attackerId);
        if (attacker == null) {
            return false;
        }

        var roster = sessions.current();
        if (roster == null) return false;
        var attackerSession = roster.member(attacker.getUniqueId());
        var victimSession = roster.member(victim.getUniqueId());
        if (attackerSession == null || victimSession == null) {
            return false;
        }
        if (attackerSession.getState() != PlayerState.IN_GAME
                || victimSession.getState() != PlayerState.IN_GAME) {
            return false;
        }

        var attackerTeam = attackerSession.getTeam();
        var victimTeam = victimSession.getTeam();
        return attackerTeam != null && attackerTeam.equals(victimTeam);
    }

    private Optional<DeathAttribution> resolveByEntityDamage(
            EntityDamageByEntityEvent event,
            Player victim
    ) {
        var damager = event.getDamager();

        if (damager instanceof Player attacker
                && selectedJobId(attacker).filter(DefaultJobIds.AVENGER::equals)
                .isPresent()) {
            return Optional.of(attribution(
                    directAvengerCauseFor(attacker),
                    attacker.getUniqueId(),
                    victim,
                    null,
                    event.getCause()
            ));
        }

        var marked = BuiltinDamageAttributionMarker.readEntitySource(damager)
                .filter(source -> isDefaultContentCause(source.causeId()))
                .map(source -> attribution(
                        adjustCauseForVictim(source.causeId(), source.ownerId(), victim),
                        source.ownerId(),
                        victim,
                        source.sourceSkillId(),
                        event.getCause()
                ));
        if (marked.isPresent()) {
            return marked;
        }

        return switch (damager) {
            case Firework firework -> resolveFirework(firework, victim, event.getCause());
            case Projectile projectile -> resolveProjectile(projectile, victim, event.getCause());
            case EvokerFangs fangs when fangs.getOwner() instanceof Player owner ->
                    Optional.of(attribution(
                            DefaultContentDeathCauses.golemFangs(),
                            owner.getUniqueId(),
                            victim,
                            DefaultSkillIds.GOLEM_RIFT_FANGS,
                            event.getCause()
                    ));
            default -> Optional.empty();
        };
    }

    private Optional<DeathAttribution> resolveFirework(
            Firework firework,
            Player victim,
            EntityDamageEvent.DamageCause damageCause
    ) {
        if (!(firework.getShooter() instanceof Player shooter)) {
            return Optional.empty();
        }
        if (selectedJobId(shooter).filter(DefaultJobIds.CREEPER::equals).isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(attribution(
                DefaultContentDeathCauses.creeperFireworkCrossbow(),
                shooter.getUniqueId(),
                victim,
                null,
                damageCause
        ));
    }

    private Optional<DeathAttribution> resolveProjectile(
            Projectile projectile,
            Player victim,
            EntityDamageEvent.DamageCause damageCause
    ) {
        var shooter = projectile.getShooter();
        if (!(shooter instanceof Player owner)) {
            return Optional.empty();
        }

        var causeId = selectedJobId(owner)
                .flatMap(jobId -> {
                    if (DefaultJobIds.MOISON.equals(jobId)) {
                        return Optional.of(DefaultContentDeathCauses.moisonArrow1());
                    }
                    if (DefaultJobIds.WOLONG.equals(jobId)) {
                        return Optional.of(DefaultContentDeathCauses.wolongArrow());
                    }
                    return Optional.empty();
                });

        return causeId.map(deathCauseId -> attribution(
                deathCauseId,
                owner.getUniqueId(),
                victim,
                null,
                damageCause
        ));
    }

    private DeathAttribution attribution(
            DeathCauseId causeId,
            UUID attackerId,
            Player victim,
            SkillId sourceSkillId,
            EntityDamageEvent.DamageCause damageCause
    ) {
        return new DeathAttribution(
                adjustCauseForVictim(causeId, attackerId, victim),
                attackerId,
                victim.getUniqueId(),
                attackerId != null && attackerId.equals(victim.getUniqueId()),
                attackerId != null && isFriendly(attackerId, victim),
                sourceSkillId,
                damageCause,
                currentTickSupplier.getAsLong()
        );
    }

    private DeathCauseId directAvengerCauseFor(Player attacker) {
        return attacker.getHealth() <= 10.0D
                ? DefaultContentDeathCauses.avengerStrongHit()
                : DefaultContentDeathCauses.avengerNormalHit();
    }

    private Optional<JobId> selectedJobId(Player player) {
        var roster = sessions.current();
        if (roster == null) return Optional.empty();
        var session = roster.member(player.getUniqueId());
        if (session == null || session.getJob() == null) {
            return Optional.empty();
        }
        return Optional.of(session.getJob());
    }

}
