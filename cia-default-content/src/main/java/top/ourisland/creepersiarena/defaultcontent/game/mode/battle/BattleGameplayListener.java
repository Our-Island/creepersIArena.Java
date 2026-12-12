package top.ourisland.creepersiarena.defaultcontent.game.mode.battle;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.projectiles.ProjectileSource;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent;
import top.ourisland.creepersiarena.api.game.death.DeathResult;
import top.ourisland.creepersiarena.api.game.player.PlayerSession;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities;
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilityChecks;
import top.ourisland.creepersiarena.paper.api.ActiveGameView;

public final class BattleGameplayListener implements Listener {

    private final ActiveGameView gameManager;
    private final PlayerSessionStore sessions;

    public BattleGameplayListener(
            ActiveGameView gameManager,
            PlayerSessionStore sessions
    ) {
        this.gameManager = gameManager;
        this.sessions = sessions;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player target)) return;
        var attacker = attackingPlayer(event);
        if (attacker == null) return;

        BattleState state = activeBattle();
        if (state == null) return;

        boolean attackerFighter = state.isFighter(attacker);
        boolean targetFighter = state.isFighter(target);
        if (attackerFighter != targetFighter) {
            event.setCancelled(true);
            return;
        }
        if (!attackerFighter) return;

        PlayerSession attackerSession = sessions.get(attacker);
        PlayerSession targetSession = sessions.get(target);
        if (sameTeam(attackerSession, targetSession)) {
            event.setCancelled(true);
        }
    }

    private Player attackingPlayer(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) return player;
        if (event.getDamager() instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player player) return player;
        }
        return null;
    }

    private BattleState activeBattle() {
        GameSession session = gameManager.active();
        if (session == null || !session.mode().equals(BattleState.TYPE)) return null;
        if (!(gameManager.timeline() instanceof BattleTimeline timeline)) return null;
        return timeline.state();
    }

    private boolean sameTeam(PlayerSession left, PlayerSession right) {
        if (left == null || right == null) return false;
        var leftTeam = left.selectedTeam();
        var rightTeam = right.selectedTeam();
        return leftTeam != null && leftTeam.equals(rightTeam);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        BattleState state = activeBattle();
        if (state == null || !state.isFighter(event.getPlayer())) return;
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        BattleState state = activeBattle();
        if (state == null || !state.isFighter(event.getPlayer())) return;
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeathResolved(ArenaPlayerDeathResolvedEvent event) {
        BattleState state = activeBattle();
        if (state == null) return;

        DeathResult result = event.result();
        var victim = result.victim();
        if (!state.isFighter(victim)) return;
        if (!result.hasKiller()) return;

        var killer = result.killer();
        if (state.recordKill(killer, victim) && DefaultContentAbilityChecks.enabled(
                gameManager.runtime(),
                gameManager.active(),
                killer,
                DefaultContentAbilities.BATTLE_PROGRESS_FEEDBACK,
                "BATTLE",
                "battle_progress_feedback"
        )) {
            killer.sendActionBar(Component.text("Battle progress ", NamedTextColor.RED)
                    .append(Component.text(state.mapProgress(), NamedTextColor.WHITE))
                    .append(Component.text("/", NamedTextColor.GRAY))
                    .append(Component.text(state.config().mapProgressTarget(), NamedTextColor.WHITE)));
        }
    }

}
