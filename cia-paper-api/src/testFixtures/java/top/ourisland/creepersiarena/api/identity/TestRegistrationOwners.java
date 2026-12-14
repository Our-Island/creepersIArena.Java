package top.ourisland.creepersiarena.api.identity;

import org.jspecify.annotations.NonNull;
import top.ourisland.creepersiarena.extension.api.ExtensionId;
import top.ourisland.creepersiarena.game.api.Namespace;

public final class TestRegistrationOwners {

    private TestRegistrationOwners() {
    }

    public static RegistrationOwner issue(String extensionId, String namespace) {
        return new TestRegistrationOwner(
                new ExtensionId(extensionId),
                new Namespace(namespace)
        );
    }

    private record TestRegistrationOwner(
            ExtensionId extensionId,
            Namespace namespace
    ) implements RegistrationOwner {

        @Override
        public @NonNull String toString() {
            return extensionId.value() + "[" + namespace.value() + "]";
        }

    }

}
