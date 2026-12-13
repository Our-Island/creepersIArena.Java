package top.ourisland.creepersiarena.core.game.lobby;

import org.bukkit.Location;
import top.ourisland.creepersiarena.api.region.Region2D;

import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class LobbyService {

    private final LobbyManager lobbyManager;

    public LobbyService(@NonNull LobbyManager lobbyManager) {
        Objects.requireNonNull(lobbyManager, "lobbyManager is marked non-null but is null");
        this.lobbyManager = lobbyManager;
    }

    public Location lobbyAnchor(@NonNull String lobbyId) {
        return lobbyManager.anchorOrSpawn(lobbyId);
    }

    public @Nullable Region2D lobbyRegion(@NonNull String lobbyId) {
        return lobbyManager.region(lobbyId);
    }

    public @Nullable EntryZone entryZone(@NonNull String lobbyId) {
        return lobbyManager.entryZone(lobbyId);
    }

}
