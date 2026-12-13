package top.ourisland.creepersiarena.api.game;

import top.ourisland.creepersiarena.api.game.arena.ArenaInstance;
import top.ourisland.creepersiarena.api.game.mode.GameModeId;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

public final class GameSession {

    private final GameModeId mode;
    private final Set<UUID> players = new HashSet<>();
    private ArenaInstance arena;

    public GameSession(
            GameModeId mode,
            ArenaInstance arena
    ) {
        this.mode = mode;
        this.arena = arena;
    }

    public @NonNull Set<UUID> players() {
        return Collections.unmodifiableSet(players);
    }

    public void addPlayer(UUID id) {
        players.add(id);
    }

    public void removePlayer(UUID id) {
        players.remove(id);
    }

    public GameModeId mode() {
        return mode;
    }

    public ArenaInstance arena() {
        return arena;
    }

    public GameSession arena(ArenaInstance arena) {
        this.arena = arena;
        return this;
    }

}
