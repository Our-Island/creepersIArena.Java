package top.ourisland.creepersiarena.api.identity;

import top.ourisland.creepersiarena.api.game.player.PlayerSession;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Owner-bound scope for extension session data keys and cleanup.
 * <p>
 * Every scope carries an opaque identity token. Creating another scope from the same owner
 * capability cannot collide with or clear keys issued by this scope. Runtime contexts cache one
 * scope for their complete lifetime.
 */
public final class ExtensionSessionData {

    private final RegistrationOwner owner;
    private final Object token = new Object();

    public ExtensionSessionData(@NonNull RegistrationOwner owner) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        this.owner = owner;
    }

    public <T> @NonNull SessionDataKey<T> key(
            @NonNull String path,
            @NonNull Class<T> type
    ) {
        return new SessionDataKey<>(this, owner, CiaKey.of(owner.namespace(), path), type);
    }

    public void clear(@NonNull PlayerSession session) {
        session.clear(this);
    }

    public boolean owns(@NonNull SessionDataKey<?> key) {
        return key.scopeToken() == token;
    }

    public RegistrationOwner owner() {
        return owner;
    }

    Object token() {
        return token;
    }

}
