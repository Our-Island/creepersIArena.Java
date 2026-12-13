package top.ourisland.creepersiarena.core.command;

import top.ourisland.creepersiarena.api.game.arena.ArenaId;
import top.ourisland.creepersiarena.api.game.mode.GameModeId;

public final class AdminRuntimeState {

    private volatile boolean entranceAllowed = true;
    private volatile double cooldownFactor = 1.0;
    private volatile double regenerationFactor = 1.0;

    private volatile GameModeId forcedNextMode;
    private volatile ArenaId forcedNextArenaId;

    public void reset() {
        entranceAllowed = true;
        cooldownFactor = 1.0;
        regenerationFactor = 1.0;
        forcedNextMode = null;
        forcedNextArenaId = null;
    }

    public boolean entranceAllowed() {
        return entranceAllowed;
    }

    public double cooldownFactor() {
        return cooldownFactor;
    }

    public double regenerationFactor() {
        return regenerationFactor;
    }

    public GameModeId forcedNextMode() {
        return forcedNextMode;
    }

    public ArenaId forcedNextArenaId() {
        return forcedNextArenaId;
    }

    public AdminRuntimeState entranceAllowed(boolean entranceAllowed) {
        this.entranceAllowed = entranceAllowed;
        return this;
    }

    public AdminRuntimeState cooldownFactor(double cooldownFactor) {
        this.cooldownFactor = cooldownFactor;
        return this;
    }

    public AdminRuntimeState regenerationFactor(double regenerationFactor) {
        this.regenerationFactor = regenerationFactor;
        return this;
    }

    public AdminRuntimeState forcedNextMode(GameModeId forcedNextMode) {
        this.forcedNextMode = forcedNextMode;
        return this;
    }

    public AdminRuntimeState forcedNextArenaId(ArenaId forcedNextArenaId) {
        this.forcedNextArenaId = forcedNextArenaId;
        return this;
    }

}
