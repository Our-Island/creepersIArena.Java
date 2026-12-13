package top.ourisland.creepersiarena.api.extension;

import top.ourisland.creepersiarena.api.identity.CiaNamespace;
import top.ourisland.creepersiarena.api.identity.ExtensionId;

import java.util.List;
import org.jspecify.annotations.NonNull;

import static java.util.Objects.requireNonNull;

/**
 * Parsed metadata from a CIA extension jar's {@code cia-extension.yml} file.
 */
public record CiaExtensionDescriptor(
        @NonNull ExtensionId id,
        @NonNull CiaNamespace namespace,
        @NonNull String name,
        @NonNull String version,
        @NonNull String mainClass,
        int apiVersion,
        @NonNull String ciaVersion,
        @NonNull List<String> authors,
        @NonNull List<CiaExtensionDependency> dependencies,
        @NonNull CiaExtensionLoadOrder loadOrder
) {

    public static final String DESCRIPTOR_ENTRY = "cia-extension.yml";
    public static final int CURRENT_API_VERSION = 1;

    public CiaExtensionDescriptor {
        requireNonNull(id, "id is marked non-null but is null");
        requireNonNull(namespace, "namespace is marked non-null but is null");
        requireNonNull(name, "name is marked non-null but is null");
        requireNonNull(version, "version is marked non-null but is null");
        requireNonNull(mainClass, "mainClass is marked non-null but is null");
        requireNonNull(ciaVersion, "ciaVersion is marked non-null but is null");
        requireNonNull(authors, "authors is marked non-null but is null");
        requireNonNull(dependencies, "dependencies is marked non-null but is null");
        requireNonNull(loadOrder, "loadOrder is marked non-null but is null");
        authors = List.copyOf(authors);
        dependencies = List.copyOf(dependencies);
    }

    public @NonNull List<ExtensionId> requiredDependencyIds() {
        return dependencies.stream()
                .filter(dependency -> !dependency.optional())
                .map(CiaExtensionDependency::id)
                .toList();
    }

    public @NonNull List<ExtensionId> optionalDependencyIds() {
        return dependencies.stream()
                .filter(CiaExtensionDependency::optional)
                .map(CiaExtensionDependency::id)
                .toList();
    }

}
