package top.ourisland.creepersiarena.api.identity;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Typed key issued by one {@link ExtensionSessionData} scope.
 * <p>
 * Equality includes the scope's opaque token. A caller cannot forge a colliding key by creating
 * another scope from the same runtime-issued {@link RegistrationOwner}.
 */
public final class SessionDataKey<T> implements CiaResourceId {

    private final Object scopeToken;
    private final RegistrationOwner owner;
    private final CiaKey key;
    private final Class<T> type;

    SessionDataKey(
            @NonNull ExtensionSessionData scope,
            @NonNull RegistrationOwner owner,
            @NonNull CiaKey key,
            @NonNull Class<T> type
    ) {
        Objects.requireNonNull(scope, "scope is marked non-null but is null");
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(key, "key is marked non-null but is null");
        Objects.requireNonNull(type, "type is marked non-null but is null");
        this.scopeToken = scope.token();
        this.owner = owner;
        this.key = key;
        this.type = type;
        if (!owner.namespace().equals(key.namespace())) {
            throw new IllegalArgumentException(
                    "Session data key namespace %s is not owned by %s".formatted(
                            key.namespace(),
                            owner
                    )
            );
        }
    }

    @Override
    public int hashCode() {
        int result = System.identityHashCode(scopeToken);
        result = 31 * result + key.hashCode();
        result = 31 * result + type.hashCode();
        return result;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof SessionDataKey<?> that && scopeToken == that.scopeToken
                && key.equals(that.key) && type.equals(that.type);
    }

    @Override
    public String toString() {
        return "%s<%s>".formatted(key.asString(), type.getName());
    }

    Object scopeToken() {
        return scopeToken;
    }

    public RegistrationOwner owner() {
        return owner;
    }

    @Override
    public CiaKey key() {
        return key;
    }

    public Class<T> type() {
        return type;
    }

}
