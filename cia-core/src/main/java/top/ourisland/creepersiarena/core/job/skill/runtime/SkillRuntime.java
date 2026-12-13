package top.ourisland.creepersiarena.core.job.skill.runtime;

import org.bukkit.entity.Player;
import top.ourisland.creepersiarena.api.ability.CoreAbilities;
import top.ourisland.creepersiarena.api.ability.IAbilityGate;
import top.ourisland.creepersiarena.api.config.ISkillConfigView;
import top.ourisland.creepersiarena.api.skill.ISkillDefinition;
import top.ourisland.creepersiarena.api.skill.SkillType;
import top.ourisland.creepersiarena.api.skill.event.SkillContext;
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore;
import top.ourisland.creepersiarena.api.skill.runtime.SkillActivationRejectedException;
import top.ourisland.creepersiarena.core.config.model.SkillConfig;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import org.jspecify.annotations.NonNull;

public final class SkillRuntime {

    private final SkillRegistry registry;
    private final ISkillStateStore store;
    private final DoubleSupplier cooldownFactor;
    private final BooleanSupplier cooldownEnabled;
    private final Supplier<? extends ISkillConfigView> skillConfig;
    private final Supplier<IAbilityGate> abilities;

    public SkillRuntime(
            @NonNull SkillRegistry registry,
            @NonNull ISkillStateStore store,
            @NonNull DoubleSupplier cooldownFactor,
            @NonNull BooleanSupplier cooldownEnabled,
            @NonNull Supplier<? extends ISkillConfigView> skillConfig,
            @NonNull Supplier<IAbilityGate> abilities
    ) {
        Objects.requireNonNull(registry, "registry is marked non-null but is null");
        Objects.requireNonNull(store, "store is marked non-null but is null");
        Objects.requireNonNull(cooldownFactor, "cooldownFactor is marked non-null but is null");
        Objects.requireNonNull(cooldownEnabled, "cooldownEnabled is marked non-null but is null");
        Objects.requireNonNull(skillConfig, "skillConfig is marked non-null but is null");
        Objects.requireNonNull(abilities, "abilities is marked non-null but is null");
        this.registry = registry;
        this.store = store;
        this.cooldownFactor = cooldownFactor;
        this.cooldownEnabled = cooldownEnabled;
        this.skillConfig = skillConfig;
        this.abilities = abilities;
    }

    public void handle(SkillContext ctx) {
        if (!skillRuntimeEnabled(ctx)) {
            return;
        }

        var p = ctx.player();
        var skills = registry.skillsOf(p);
        if (skills.isEmpty()) {
            return;
        }

        var pid = p.getUniqueId();
        long now = ctx.nowTick();

        double f = cooldownFactor.getAsDouble();
        if (Double.isNaN(f) || Double.isInfinite(f) || f < 0) {
            f = 1.0;
        }

        for (var def : skills) {
            if (def == null) {
                continue;
            }

            if (def.type() == SkillType.ACTIVE) {
                var src = ctx.sourceSkillId();
                if (src == null || !src.equals(def.id())) {
                    continue;
                }
            }

            if (!matchesAnyTrigger(def, ctx)) {
                continue;
            }

            int baseCdSec = cooldownEnabled.getAsBoolean()
                    ? Math.max(0, skillConfig().cooldownSeconds(def.id(), def.cooldownSeconds()))
                    : 0;
            int scaledCdSec = (baseCdSec == 0)
                    ? 0
                    : (int) Math.ceil(baseCdSec * f);

            if (scaledCdSec > 0 && store.isCoolingDown(pid, def.id(), now)) {
                continue;
            }

            try {
                def.executor().execute(ctx, store);
            } catch (SkillActivationRejectedException _) {
                continue;
            }

            if (scaledCdSec > 0) {
                long endTick = now + (long) scaledCdSec * 20L;
                store.cooldownEndsAtTick(pid, def.id(), endTick);
            }
        }
    }

    private boolean skillRuntimeEnabled(SkillContext ctx) {
        return isRuntimeEnabled(ctx.player(), "skill_runtime");
    }

    private boolean matchesAnyTrigger(ISkillDefinition def, SkillContext ctx) {
        var triggers = def.triggers();
        if (triggers == null || triggers.isEmpty()) {
            return false;
        }
        for (var t : triggers) {
            try {
                if (t != null && t.matches(ctx)) {
                    return true;
                }
            } catch (Throwable _) {
            }
        }
        return false;
    }

    public ISkillConfigView skillConfig() {
        var config = skillConfig.get();
        return config == null
                ? SkillConfig.defaults()
                : config;
    }

    public boolean isRuntimeEnabled(
            Player player,
            String reason
    ) {
        var gate = abilities.get();
        return gate != null && gate.isEnabled(
                CoreAbilities.SKILL_RUNTIME,
                player,
                reason == null
                        ? "skill_runtime"
                        : reason
        );
    }

    public ISkillStateStore store() {
        return store;
    }

}
