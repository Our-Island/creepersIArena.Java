package top.ourisland.creepersiarena.core.job.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.api.game.player.PlayerState;
import top.ourisland.creepersiarena.api.game.rest.IRestStateService;
import top.ourisland.creepersiarena.api.skill.event.SkillContext;
import top.ourisland.creepersiarena.api.skill.event.impl.InteractEvent;
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime;
import top.ourisland.creepersiarena.core.job.skill.ui.SkillItemCodec;

import java.util.Objects;
import java.util.function.LongSupplier;
import org.jspecify.annotations.NonNull;

public final class SkillUiListener implements Listener {

    private final PlayerSessionStore sessions;
    private final SkillItemCodec codec;
    private final SkillRuntime runtime;
    private final Plugin plugin;
    private final LongSupplier nowTick;
    private final IRestStateService restState;

    public SkillUiListener(
            @NonNull PlayerSessionStore sessions,
            @NonNull SkillItemCodec codec,
            @NonNull SkillRuntime runtime,
            @NonNull Plugin plugin,
            @NonNull LongSupplier nowTick,
            IRestStateService restState
    ) {
        Objects.requireNonNull(sessions, "sessions is marked non-null but is null");
        Objects.requireNonNull(codec, "codec is marked non-null but is null");
        Objects.requireNonNull(runtime, "runtime is marked non-null but is null");
        Objects.requireNonNull(plugin, "plugin is marked non-null but is null");
        Objects.requireNonNull(nowTick, "nowTick is marked non-null but is null");
        this.sessions = sessions;
        this.codec = codec;
        this.runtime = runtime;
        this.plugin = plugin;
        this.nowTick = nowTick;
        this.restState = restState;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (e.getAction() == Action.PHYSICAL) {
            return;
        }

        var p = e.getPlayer();
        var s = sessions.get(p);
        if (s == null || s.state() != PlayerState.IN_GAME) {
            return;
        }

        var item = e.getItem();
        if (item == null) {
            return;
        }

        var skillId = codec.readSkillId(item);
        if (skillId == null) {
            return;
        }

        if (!runtime.isRuntimeEnabled(p, "skill_interact")) {
            return;
        }

        e.setCancelled(true);
        if (restState != null) {
            restState.breakRest(p, "used_skill");
        }

        long tick = nowTick.getAsLong();
        runtime.handle(new SkillContext(
                p,
                plugin,
                new InteractEvent(e.getAction(), true),
                item,
                skillId,
                tick,
                runtime.skillConfig()
        ));
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }

        var s = sessions.get(p);
        if (s == null || s.state() != PlayerState.IN_GAME) {
            return;
        }

        var cur = e.getCurrentItem();
        var cursor = e.getCursor();

        if ((cur != null && codec.isSkillItem(cur)) || codec.isSkillItem(cursor)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }

        var s = sessions.get(p);
        if (s == null || s.state() != PlayerState.IN_GAME) {
            return;
        }

        if (codec.isSkillItem(e.getOldCursor())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        var s = sessions.get(e.getPlayer());
        if (s == null || !s.state().isInGame()) {
            return;
        }

        e.setCancelled(true);
    }

}
