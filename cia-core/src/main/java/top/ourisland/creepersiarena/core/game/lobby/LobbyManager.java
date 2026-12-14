package top.ourisland.creepersiarena.core.game.lobby;

import org.bukkit.Location;
import org.bukkit.World;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.region.Bounds2D;
import top.ourisland.creepersiarena.api.region.Region2D;
import top.ourisland.creepersiarena.core.config.model.GlobalConfig;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class LobbyManager {

    private final World world;
    private final Logger logger;

    private volatile Map<String, LobbyInstance> lobbies = Map.of();

    public LobbyManager(
            @NonNull World world,
            @NonNull Logger logger
    ) {
        Objects.requireNonNull(world, "world is marked non-null but is null");
        Objects.requireNonNull(logger, "logger is marked non-null but is null");
        this.world = world;
        this.logger = logger;
    }

    public Runnable checkpoint() {
        var previous = lobbies;
        return () -> lobbies = previous;
    }

    public void reload(@NonNull GlobalConfig globalConfig) {
        Objects.requireNonNull(globalConfig, "globalConfig is marked non-null but is null");
        logger.info("[Lobby] Starting to (re)load lobbies...");
        var loaded = new LinkedHashMap<String, LobbyInstance>();

        for (var e : globalConfig.lobbies().entrySet()) {
            String lobbyId = e.getKey();
            GlobalConfig.Lobby lob = e.getValue();

            Location anchor = new Location(world, lob.x() + 0.5, lob.y(), lob.z() + 0.5);

            double minX = Math.min(lob.fromX(), lob.toX());
            double maxX = Math.max(lob.fromX(), lob.toX());
            double minZ = Math.min(lob.fromZ(), lob.toZ());
            double maxZ = Math.max(lob.fromZ(), lob.toZ());

            Bounds2D b = Bounds2D.of(minX, minZ, maxX, maxZ);
            Region2D region = new Region2D(world, b);

            EntryZone entryZone = null;
            var entry = lob.entry();
            if (entry != null && entry.timeMs() > 0) {
                entryZone = EntryZone.of(
                        entry.timeMs(),
                        entry.fromX(), entry.fromY(), entry.fromZ(),
                        entry.toX(), entry.toY(), entry.toZ()
                );
                logger.info(
                        "[Lobby] Lobby entry loaded: id={} timeMs={} box=[({}, {}, {}) -> ({}, {}, {})]",
                        lobbyId,
                        entryZone.timeMs(),
                        entryZone.minX(), entryZone.minY(), entryZone.minZ(),
                        entryZone.maxX(), entryZone.maxY(), entryZone.maxZ()
                );
            }

            loaded.put(lobbyId, new LobbyInstance(lobbyId, anchor, region, entryZone));

            logger.info(
                    "[Lobby] Lobby loaded: id={} anchor=({}, {}, {}) bounds=[({}, {}) -> ({}, {})]",
                    lobbyId,
                    (int) anchor.getX(), (int) anchor.getY(), (int) anchor.getZ(),
                    b.minX(), b.minZ(), b.maxX(), b.maxZ()
            );
        }

        if (!loaded.containsKey("hub")) {
            logger.warn("[Lobby] Lobby 'hub' is not configured in config.yml (lobbies.hub).");
        }
        if (!loaded.containsKey("death")) {
            logger.warn("[Lobby] Lobby 'death' is not configured in config.yml (lobbies.death).");
        }

        lobbies = Map.copyOf(loaded);
        logger.info("[Lobby] Finished (re)loading lobbies. (lobbies={})", lobbies.size());
    }

    public @Nullable LobbyInstance getLobby(String id) {
        return lobbies.get(id);
    }

    public Location anchorOrSpawn(String id) {
        var l = lobbies.get(id);
        return (l == null)
                ? world.getSpawnLocation()
                : l.anchor().clone();
    }

    public @Nullable Region2D region(String id) {
        var l = lobbies.get(id);
        return (l == null)
                ? null
                : l.region();
    }

    public @Nullable EntryZone entryZone(String id) {
        var l = lobbies.get(id);
        return (l == null)
                ? null
                : l.entryZone();
    }

}
