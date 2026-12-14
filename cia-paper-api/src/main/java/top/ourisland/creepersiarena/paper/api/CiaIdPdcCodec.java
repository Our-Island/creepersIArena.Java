package top.ourisland.creepersiarena.paper.api;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;

import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Canonical PDC codec for CIA resource identifiers.
 */
public final class CiaIdPdcCodec {

    private CiaIdPdcCodec() {
    }

    public static void write(
            @NonNull PersistentDataContainer container,
            @NonNull NamespacedKey field,
            @NonNull CiaResourceId id
    ) {
        Objects.requireNonNull(container, "container is marked non-null but is null");
        Objects.requireNonNull(field, "field is marked non-null but is null");
        Objects.requireNonNull(id, "id is marked non-null but is null");
        container.set(field, PersistentDataType.STRING, id.asString());
    }

    public static <T extends CiaResourceId> @Nullable T read(
            @NonNull PersistentDataContainer container,
            @NonNull NamespacedKey field,
            @NonNull Function<ContentId, T> factory
    ) {
        Objects.requireNonNull(container, "container is marked non-null but is null");
        Objects.requireNonNull(field, "field is marked non-null but is null");
        Objects.requireNonNull(factory, "factory is marked non-null but is null");
        String raw = container.get(field, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        return factory.apply(ContentId.parse(raw));
    }

}
