package top.ourisland.creepersiarena.core.identity;

import org.bukkit.NamespacedKey;
import org.jspecify.annotations.NonNull;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

/**
 * Bukkit boundary adapter for CIA resource identifiers.
 */
public final class CiaBukkitKeys {

    private CiaBukkitKeys() {
    }

    public static @NonNull ContentId fromBukkit(@NonNull NamespacedKey key) {
        return new ContentId(new Namespace(key.getNamespace()), key.getKey());
    }

    public static @NonNull NamespacedKey toBukkit(@NonNull ContentId key) {
        return new NamespacedKey(key.namespace().value(), key.path());
    }

}
