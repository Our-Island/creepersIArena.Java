package top.ourisland.creepersiarena.core.identity;

import top.ourisland.creepersiarena.api.identity.RegistrationOwner;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Registry entry carrying the exact owner and typed registry id.
 */
public record RegisteredComponent<K, T>(
        @NonNull RegistrationOwner owner,
        @NonNull K id,
        @NonNull T value
) {

    public RegisteredComponent {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(id, "id is marked non-null but is null");
        Objects.requireNonNull(value, "value is marked non-null but is null");
    }

}
