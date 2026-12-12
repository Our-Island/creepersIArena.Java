package top.ourisland.creepersiarena.core.extension.loading;

import top.ourisland.creepersiarena.api.ICiaExtensionContext;
import top.ourisland.creepersiarena.api.extension.CiaExtensionDescriptor;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;
import top.ourisland.creepersiarena.extension.runtime.CiaExtensionClassLoader;

import java.nio.file.Path;

public abstract class ManagedExtensionContext implements ICiaExtensionContext {

    abstract void unregisterOwnedComponents();

    abstract ExtensionRegistrationSnapshot snapshot();

    @FunctionalInterface
    public interface Factory {

        ManagedExtensionContext create(
                CiaExtensionDescriptor descriptor,
                RegistrationOwner owner,
                CiaExtensionClassLoader classLoader,
                Path jarPath,
                Path dataFolder
        );

    }

}
