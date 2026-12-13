package top.ourisland.creepersiarena.core.extension.loading;

import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.extension.CiaExtensionDescriptor;
import top.ourisland.creepersiarena.api.extension.ICiaExtension;
import top.ourisland.creepersiarena.api.identity.ExtensionId;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.extension.runtime.CiaExtensionClassLoader;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.IntStream;
import org.jspecify.annotations.NonNull;

public final class CiaExtensionManager {

    public static final String EXTENSION_FILE_SUFFIX = ".cia.jar";

    private final ManagedExtensionContext.Factory contexts;
    private final ExtensionDiscovery discovery;
    private final NamespaceRegistry namespaces;
    private final Path extensionsDirectory;
    private final Path extensionDataDirectory;
    private final ClassLoader parentClassLoader;
    private final Logger log;
    private final List<LoadedCiaExtension> loadedExtensions = new ArrayList<>();
    private final List<CiaExtensionLoadFailure> loadFailures = new ArrayList<>();

    public CiaExtensionManager(
            @NonNull Path extensionsDirectory,
            @NonNull Path extensionDataDirectory,
            @NonNull ClassLoader parentClassLoader,
            @NonNull Logger log,
            @NonNull String runtimeCiaVersion,
            @NonNull NamespaceRegistry namespaces,
            ManagedExtensionContext.@NonNull Factory contexts
    ) {
        Objects.requireNonNull(
                extensionsDirectory,
                "extensionsDirectory is marked non-null but is null"
        );
        Objects.requireNonNull(
                extensionDataDirectory,
                "extensionDataDirectory is marked non-null but is null"
        );
        Objects.requireNonNull(
                parentClassLoader,
                "parentClassLoader is marked non-null but is null"
        );
        Objects.requireNonNull(log, "log is marked non-null but is null");
        Objects.requireNonNull(
                runtimeCiaVersion,
                "runtimeCiaVersion is marked non-null but is null"
        );
        Objects.requireNonNull(namespaces, "namespaces is marked non-null but is null");
        Objects.requireNonNull(contexts, "contexts is marked non-null but is null");
        this.extensionsDirectory = extensionsDirectory;
        this.extensionDataDirectory = extensionDataDirectory;
        this.parentClassLoader = parentClassLoader;
        this.log = log;
        this.namespaces = namespaces;
        this.contexts = contexts;
        this.discovery = new ExtensionDiscovery(
                CiaExtensionDescriptor.CURRENT_API_VERSION,
                runtimeCiaVersion
        );
    }

    public Path extensionsDirectory() {
        return extensionsDirectory;
    }

    public @NonNull List<LoadedCiaExtension> loadedExtensions() {
        return List.copyOf(loadedExtensions);
    }

    public @NonNull List<CiaExtensionLoadFailure> loadFailures() {
        return List.copyOf(loadFailures);
    }

    public LoadedCiaExtension loadedExtension(ExtensionId id) {
        return id == null
                ? null
                : loadedExtensions.stream()
                        .filter(loaded -> loaded.descriptor().id().equals(id))
                        .findFirst()
                        .orElse(null);
    }

    public CiaExtensionLoadFailure loadFailure(ExtensionId id) {
        return id == null
                ? null
                : loadFailures.stream()
                        .filter(failure -> failure.id().equals(id))
                        .findFirst()
                        .orElse(null);
    }

    public void loadAll() {
        createDirectory(extensionsDirectory, "extensions directory");
        createDirectory(extensionDataDirectory, "extension data directory");

        var ordered = discovery.scan(extensionsDirectory);
        loadFailures.clear();

        if (ordered.isEmpty()) {
            log.info("[Extension] No CIA extension jars found in {}", extensionsDirectory);
            return;
        }

        if (!loadedExtensions.isEmpty()) {
            throw new CiaExtensionLoadException("Extensions are already loaded");
        }

        claimNamespaces(ordered);
        log.info("[Extension] Loading {} CIA extension(s)...", ordered.size());

        var successfullyLoaded = new HashSet<ExtensionId>();
        ordered.forEach(candidate -> {
            var missingLoadedDependency = candidate.descriptor().requiredDependencyIds().stream()
                    .filter(dependencyId -> !successfullyLoaded.contains(dependencyId))
                    .findFirst();
            if (missingLoadedDependency.isPresent()) {
                namespaces.release(candidate.owner());
                var message = "Required extension " + missingLoadedDependency.get()
                        + " did not load successfully";
                loadFailures.add(new CiaExtensionLoadFailure(
                        candidate.descriptor().id(),
                        candidate.jarPath(),
                        message
                ));
                log.warn("[Extension] Skipping {}: {}", candidate.descriptor().id(), message);
                return;
            }
            try {
                loadedExtensions.add(load(candidate));
                successfullyLoaded.add(candidate.descriptor().id());
            } catch (RuntimeException ex) {
                namespaces.release(candidate.owner());
                loadFailures.add(new CiaExtensionLoadFailure(
                        candidate.descriptor().id(),
                        candidate.jarPath(),
                        ex.getMessage()
                ));
                log.warn(
                        "[Extension] Failed to load {}: {}",
                        candidate.jarPath(),
                        ex.getMessage(),
                        ex
                );
            }
        });

        log.info("[Extension] Loaded {} CIA extension(s).", loadedExtensions.size());
    }

    private void createDirectory(Path path, String label) {
        try {
            Files.createDirectories(path);
        } catch (IOException ex) {
            throw new CiaExtensionLoadException("Failed to create " + label + ": " + path, ex);
        }
    }

    private void claimNamespaces(List<ExtensionCandidate> candidates) {
        List<RegistrationOwner> claimed = new ArrayList<>();
        try {
            candidates.forEach(candidate -> {
                namespaces.claim(candidate.owner());
                claimed.add(candidate.owner());
            });
        } catch (RuntimeException exception) {
            claimed.forEach(namespaces::release);
            throw new CiaExtensionLoadException("Failed to claim extension namespaces", exception);
        }
    }

    private LoadedCiaExtension load(ExtensionCandidate candidate) {
        var descriptor = candidate.descriptor();
        var jarPath = candidate.jarPath();

        CiaExtensionClassLoader classLoader;
        try {
            classLoader = new CiaExtensionClassLoader(
                    new URL[]{jarPath.toUri().toURL()},
                    parentClassLoader
            );
        } catch (MalformedURLException ex) {
            throw new CiaExtensionLoadException("Invalid extension jar URL: " + jarPath, ex);
        }

        ManagedExtensionContext context = null;
        try {
            var extension = findMainExtension(descriptor, classLoader);
            context = contexts.create(
                    descriptor,
                    candidate.owner(),
                    classLoader,
                    jarPath,
                    extensionDataDirectory.resolve(descriptor.id().value())
            );
            createDirectory(context.dataFolder(), "data folder for extension " + descriptor.id());
            extension.onLoad(context);
            log.info(
                    "[Extension] Loaded {} {} from {}",
                    descriptor.id(),
                    descriptor.version(),
                    jarPath.getFileName()
            );
            return new LoadedCiaExtension(descriptor, jarPath, classLoader, extension, context);
        } catch (Throwable throwable) {
            if (context != null) {
                try {
                    context.unregisterOwnedComponents();
                } catch (Throwable cleanupFailure) {
                    throwable.addSuppressed(cleanupFailure);
                }
            }
            closeQuietly(classLoader, descriptor.id());
            throw new CiaExtensionLoadException(
                    "Failed to load extension " + descriptor.id(),
                    throwable
            );
        }
    }

    private ICiaExtension findMainExtension(
            CiaExtensionDescriptor descriptor,
            ClassLoader classLoader
    ) {
        var loader = ServiceLoader.load(ICiaExtension.class, classLoader);
        var providers = new ArrayList<ICiaExtension>();
        for (var provider : loader) providers.add(provider);

        if (providers.isEmpty()) {
            throw new CiaExtensionLoadException(
                    "No ServiceLoader provider for " + ICiaExtension.class.getName() + " in "
                            + descriptor.id()
            );
        }

        for (var provider : providers) {
            if (provider.getClass().getName().equals(descriptor.mainClass())) {
                return provider;
            }
        }

        var discovered = providers.stream()
                .map(provider -> provider.getClass().getName())
                .sorted()
                .toList();
        throw new CiaExtensionLoadException(
                "Descriptor main class " + descriptor.mainClass()
                        + " was not provided by ServiceLoader; found " + discovered
        );
    }

    private void closeQuietly(CiaExtensionClassLoader classLoader, ExtensionId extensionId) {
        try {
            classLoader.close();
        } catch (IOException ex) {
            log.warn(
                    "[Extension] Failed to close class loader for {}: {}",
                    extensionId,
                    ex.getMessage(),
                    ex
            );
        }
    }

    LoadedCiaExtension load(Path jarPath) {
        var candidate = discovery.read(jarPath);
        namespaces.claim(candidate.owner());
        try {
            return load(candidate);
        } catch (RuntimeException exception) {
            namespaces.release(candidate.owner());
            throw exception;
        }
    }

    public void enableAll() {
        List.copyOf(loadedExtensions).forEach(loaded -> {
            try {
                loaded.extension().onEnable(loaded.context());
                loaded.markEnabled();
                log.info(
                        "[Extension] Enabled {} {}",
                        loaded.descriptor().id(),
                        loaded.descriptor().version()
                );
            } catch (Throwable throwable) {
                loadFailures.add(new CiaExtensionLoadFailure(
                        loaded.descriptor().id(),
                        loaded.jarPath(),
                        throwable.getMessage()
                ));
                rollbackLoadedExtensions();
                throw new CiaExtensionLoadException(
                        "Failed to enable extension " + loaded.descriptor().id(),
                        throwable
                );
            }
        });
    }

    private void rollbackLoadedExtensions() {
        IntStream.iterate(
                        loadedExtensions.size() - 1,
                        index -> index >= 0,
                        index -> index - 1
                )
                .mapToObj(loadedExtensions::get)
                .forEach(loaded -> {
                    if (loaded.enabled()) {
                        try {
                            loaded.extension().onDisable(loaded.context());
                            loaded.markDisabled();
                        } catch (Throwable disableFailure) {
                            log.warn(
                                    "[Extension] Failed to disable {} during rollback: {}",
                                    loaded.descriptor().id(),
                                    disableFailure.getMessage(),
                                    disableFailure
                            );
                        }
                    }
                    try {
                        loaded.runtimeContext().unregisterOwnedComponents();
                    } catch (Throwable cleanupFailure) {
                        log.warn(
                                "[Extension] Failed to unregister {} during rollback: {}",
                                loaded.descriptor().id(),
                                cleanupFailure.getMessage(),
                                cleanupFailure
                        );
                    } finally {
                        namespaces.release(loaded.runtimeContext().owner());
                        closeQuietly(loaded.classLoader(), loaded.descriptor().id());
                    }
                });
        loadedExtensions.clear();
    }

    public void disableAll() {
        IntStream.iterate(
                        loadedExtensions.size() - 1,
                        i -> i >= 0,
                        i -> i - 1
                )
                .mapToObj(loadedExtensions::get)
                .forEach(loaded -> {
                    try {
                        loaded.extension().onDisable(loaded.context());
                        loaded.markDisabled();
                        log.info("[Extension] Disabled {}", loaded.descriptor().id());
                    } catch (Throwable throwable) {
                        log.warn(
                                "[Extension] Failed to disable {}: {}",
                                loaded.descriptor().id(), throwable.getMessage(), throwable
                        );
                    } finally {
                        try {
                            loaded.runtimeContext().unregisterOwnedComponents();
                        } catch (Throwable cleanupFailure) {
                            log.warn(
                                    "[Extension] Failed to unregister {}: {}",
                                    loaded.descriptor().id(),
                                    cleanupFailure.getMessage(),
                                    cleanupFailure
                            );
                        } finally {
                            namespaces.release(loaded.runtimeContext().owner());
                            closeQuietly(loaded.classLoader(), loaded.descriptor().id());
                        }
                    }
                });
        loadedExtensions.clear();
    }

}
