package top.ourisland.creepersiarena.core.extension.loading;

import top.ourisland.creepersiarena.api.ICiaExtensionContext;
import top.ourisland.creepersiarena.api.extension.CiaExtensionDescriptor;
import top.ourisland.creepersiarena.api.extension.ICiaExtension;
import top.ourisland.creepersiarena.extension.runtime.CiaExtensionClassLoader;

import java.nio.file.Path;
import java.time.Instant;

public final class LoadedCiaExtension {

    private final CiaExtensionDescriptor descriptor;
    private final Path jarPath;
    private final CiaExtensionClassLoader classLoader;
    private final ICiaExtension extension;
    private final ManagedExtensionContext context;
    private final Instant loadedAt;
    private boolean enabled;

    public LoadedCiaExtension(
            CiaExtensionDescriptor descriptor,
            Path jarPath,
            CiaExtensionClassLoader classLoader,
            ICiaExtension extension,
            ManagedExtensionContext context
    ) {
        this.descriptor = descriptor;
        this.jarPath = jarPath;
        this.classLoader = classLoader;
        this.extension = extension;
        this.context = context;
        this.loadedAt = Instant.now();
    }

    public ICiaExtensionContext context() {
        return context;
    }

    ManagedExtensionContext runtimeContext() {
        return context;
    }

    void markEnabled() {
        enabled = true;
    }

    void markDisabled() {
        enabled = false;
    }

    public ExtensionRegistrationSnapshot registrations() {
        return context.snapshot();
    }

    public CiaExtensionDescriptor descriptor() {
        return descriptor;
    }

    public Path jarPath() {
        return jarPath;
    }

    public CiaExtensionClassLoader classLoader() {
        return classLoader;
    }

    public ICiaExtension extension() {
        return extension;
    }

    public Instant loadedAt() {
        return loadedAt;
    }

    public boolean enabled() {
        return enabled;
    }

}
