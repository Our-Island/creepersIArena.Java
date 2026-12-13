package top.ourisland.creepersiarena.api.identity;

import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;

/**
 * Identity of an extension package. It is intentionally distinct from a content namespace.
 */
public record ExtensionId(
        @NonNull String value
) {

    private static final Pattern VALID = Pattern.compile("[a-z0-9][a-z0-9._-]*");

    public ExtensionId {
        Objects.requireNonNull(value, "value is marked non-null but is null");
        if (!VALID.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid CIA extension id: " + value);
        }
    }

    public static @NonNull ExtensionId parse(String value) {
        return new ExtensionId(value);
    }

    @Override
    public @NonNull String toString() {
        return value;
    }

}
