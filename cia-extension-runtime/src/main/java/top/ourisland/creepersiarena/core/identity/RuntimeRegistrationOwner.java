package top.ourisland.creepersiarena.core.identity;

import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.ExtensionId;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

record RuntimeRegistrationOwner(
        ExtensionId extensionId,
        CiaNamespace namespace
) implements RegistrationOwner {

    RuntimeRegistrationOwner(
            @NonNull ExtensionId extensionId,
            @NonNull CiaNamespace namespace
    ) {
        Objects.requireNonNull(extensionId, "extensionId is marked non-null but is null");
        Objects.requireNonNull(namespace, "namespace is marked non-null but is null");
        this.extensionId = extensionId;
        this.namespace = namespace;
    }

    @Override
    public @NonNull String toString() {
        return extensionId.value() + "[" + namespace.value() + "]";
    }

}
