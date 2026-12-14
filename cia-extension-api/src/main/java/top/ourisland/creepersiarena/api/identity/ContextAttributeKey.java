package top.ourisland.creepersiarena.api.identity;

import top.ourisland.creepersiarena.game.api.ContentId;
import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Typed key issued by one {@link ExtensionContextAttributes} scope.
 * <p>
 * Equality includes the scope's opaque token, so creating another scope from the same
 * runtime-issued owner cannot collide with another extension context's attributes.
 */
public final class ContextAttributeKey<T> implements CiaResourceId {

    private final Object scopeToken;
    private final RegistrationOwner owner;
    private final ContentId key;
    private final Class<T> type;

    ContextAttributeKey(
            @NonNull ExtensionContextAttributes scope,
            @NonNull RegistrationOwner owner,
            @NonNull ContentId key,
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
                    "Context attribute key namespace %s is not owned by %s".formatted(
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
        return other instanceof ContextAttributeKey<?> that && scopeToken == that.scopeToken
                && key.equals(that.key) && type.equals(that.type);
    }

    @Override
    public String toString() {
        return key.asString() + "<" + type.getName() + ">";
    }

    public RegistrationOwner owner() {
        return owner;
    }

    @Override
    public ContentId key() {
        return key;
    }

    public Class<T> type() {
        return type;
    }

}
