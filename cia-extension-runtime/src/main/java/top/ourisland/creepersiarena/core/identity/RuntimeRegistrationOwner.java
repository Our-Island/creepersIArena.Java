package top.ourisland.creepersiarena.core.identity;

import top.ourisland.creepersiarena.api.identity.RegistrationOwner;
import top.ourisland.creepersiarena.extension.api.ExtensionId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

record RuntimeRegistrationOwner(
        ExtensionId extensionId,
        Namespace namespace
) implements RegistrationOwner {

    RuntimeRegistrationOwner(
            @NonNull ExtensionId extensionId,
            @NonNull Namespace namespace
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
