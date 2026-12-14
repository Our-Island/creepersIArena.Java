package top.ourisland.creepersiarena.api.economy;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record WalletReasonId(
        @NonNull ContentId key
) implements CiaResourceId {

    public WalletReasonId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull WalletReasonId parse(String raw) {
        return new WalletReasonId(ContentId.parse(raw));
    }

    public static @NonNull WalletReasonId of(ContentId key) {
        return new WalletReasonId(key);
    }

    public static @NonNull WalletReasonId of(
            Namespace namespace,
            String path
    ) {
        return new WalletReasonId(new ContentId(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
