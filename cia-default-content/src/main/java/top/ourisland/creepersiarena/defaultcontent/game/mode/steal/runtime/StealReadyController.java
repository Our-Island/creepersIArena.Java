package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.runtime;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import top.ourisland.creepersiarena.api.game.GameSession;
import top.ourisland.creepersiarena.api.game.mode.GameRuntime;
import top.ourisland.creepersiarena.api.game.player.PlayerSession;
import top.ourisland.creepersiarena.api.game.player.PlayerState;
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.model.StealTeam;
import top.ourisland.creepersiarena.paper.api.LobbyKits;
import top.ourisland.creepersiarena.paper.api.Msg;

import java.util.List;

/**
 * Owns steal's waiting ready control: state transitions, item detection, and inventory rendering.
 */
final class StealReadyController {

    private final GameRuntime runtime;
    private final StealMatch match;
    private final LobbyKits lobbyItems;
    private final StealReadyItemCodec readyItems = new StealReadyItemCodec();

    StealReadyController(
            GameRuntime runtime,
            StealMatch match
    ) {
        this.runtime = runtime;
        this.match = match;
        this.lobbyItems = runtime.requireService(LobbyKits.class);
    }

    boolean isReadyButton(ItemStack item) {
        return readyItems.isReadyButton(item);
    }

    void refreshWaiting(
            Player player,
            PlayerSession session,
            int ready,
            int required
    ) {
        if (player == null || session == null || session.state() != PlayerState.HUB) {
            return;
        }

        var inventory = player.getInventory();
        var desired = readyItems.readyButton(StealPlayerState.ready(session), ready, required);
        if (!readyItems.isReadyButton(inventory.getItem(0))) {
            lobbyItems.applyHubKit(
                    player,
                    session,
                    List.of(StealTeam.RED.id(), StealTeam.BLUE.id()),
                    false
            );
        }
        if (!desired.isSimilar(inventory.getItem(0))) {
            inventory.setItem(0, desired);
        }
    }

    void decorateWaitingInventory(PlayerSession session, PlayerInventory inventory) {
        decorateWaitingInventory(session, inventory, countReadyOnline(), requiredReadyPlayers());
    }

    void decorateWaitingInventory(
            PlayerSession session,
            PlayerInventory inventory,
            int ready,
            int required
    ) {
        if (session == null || inventory == null || !isWaitingPhase()) {
            return;
        }
        inventory.setItem(
                0,
                readyItems.readyButton(StealPlayerState.ready(session), ready, required)
        );
    }

    int countReadyOnline() {
        var count = 0;
        for (var player : Bukkit.getOnlinePlayers()) {
            var session = runtime.sessionStore().get(player);
            if (StealPlayerState.ready(session)) {
                count++;
            }
        }
        return count;
    }

    int requiredReadyPlayers() {
        return match.getConfig().requiredReadyPlayers(Bukkit.getOnlinePlayers().size());
    }

    private boolean isWaitingPhase() {
        return match.getState().getWaiting();
    }

    boolean toggleReady(Player player, GameSession game) {
        if (player == null || game == null) {
            return false;
        }
        var session = runtime.sessionStore().getOrCreate(player);
        if (!canToggleReady(session)) {
            Msg.actionBar(player, Component.text("当前阶段不能切换准备", NamedTextColor.RED));
            return false;
        }

        var next = !StealPlayerState.ready(session);
        StealPlayerState.ready(session, next);
        StealPlayerState.participant(session, false);
        StealPlayerState.alive(session, false);
        if (next) {
            if (!game.players().contains(player.getUniqueId())) {
                game.addPlayer(player.getUniqueId());
            }
        } else {
            game.removePlayer(player.getUniqueId());
        }

        decorateWaitingInventory(
                session,
                player.getInventory(),
                countReadyOnline(),
                requiredReadyPlayers()
        );
        player.playSound(
                player,
                next
                        ? Sound.BLOCK_NOTE_BLOCK_PLING
                        : Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO,
                SoundCategory.PLAYERS,
                1.0f,
                next
                        ? 2.0f
                        : 1.0f
        );
        Msg.actionBar(
                player, next
                        ? Component.text("✪ 你已准备加入偷窃模式", NamedTextColor.GREEN)
                        : Component.text("✪ 你取消了准备", NamedTextColor.GRAY)
        );
        return true;
    }

    private boolean canToggleReady(PlayerSession session) {
        return session != null && session.state() == PlayerState.HUB && isWaitingPhase();
    }

}
