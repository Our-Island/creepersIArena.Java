package top.ourisland.creepersiarena.api.identity;

import top.ourisland.creepersiarena.game.api.ContentId;
import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Owner-bound scope for ability-context attribute keys.
 * <p>
 * The opaque scope token prevents a separately created scope with the same owner from colliding
 * with keys issued by this scope. Runtime extension contexts cache one instance for their complete
 * lifetime.
 */
public final class ExtensionContextAttributes {

    private final RegistrationOwner owner;
    private final Object token = new Object();

    public ExtensionContextAttributes(@NonNull RegistrationOwner owner) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        this.owner = owner;
    }

    public <T> @NonNull ContextAttributeKey<T> key(
            @NonNull String path,
            @NonNull Class<T> type
    ) {
        return new ContextAttributeKey<>(this, owner, new ContentId(owner.namespace(), path), type);
    }

    public RegistrationOwner owner() {
        return owner;
    }

    Object token() {
        return token;
    }

}
