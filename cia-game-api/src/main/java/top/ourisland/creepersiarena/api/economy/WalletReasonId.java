package top.ourisland.creepersiarena.api.economy;

import top.ourisland.creepersiarena.api.identity.CiaKey;
import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.CiaResourceId;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Domain-specific globally namespaced resource identifier.
 */
public record WalletReasonId(
        @NonNull CiaKey key
) implements CiaResourceId {

    public WalletReasonId {
        Objects.requireNonNull(key, "key is marked non-null but is null");
    }

    public static @NonNull WalletReasonId parse(String raw) {
        return new WalletReasonId(CiaKey.parse(raw));
    }

    public static @NonNull WalletReasonId of(CiaKey key) {
        return new WalletReasonId(key);
    }

    public static @NonNull WalletReasonId of(
            CiaNamespace namespace,
            String path
    ) {
        return new WalletReasonId(CiaKey.of(namespace, path));
    }

    @Override
    public @NonNull String toString() {
        return asString();
    }

}
