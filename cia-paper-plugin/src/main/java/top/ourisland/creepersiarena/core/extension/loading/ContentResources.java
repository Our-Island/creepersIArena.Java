package top.ourisland.creepersiarena.core.extension.loading;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.extension.api.Descriptor;
import top.ourisland.creepersiarena.extension.runtime.CiaExtensionClassLoader;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import org.jspecify.annotations.NonNull;

final class ContentResources {

    private final BootstrapRuntime rt;
    private final Descriptor descriptor;
    private final ClassLoader classLoader;
    private final Path pluginDataFolder;
    private final List<String> installedResources = new ArrayList<>();
    private final List<String> mergedYamlResources = new ArrayList<>();
    private final List<String> mergedPropertiesResources = new ArrayList<>();

    ContentResources(
            BootstrapRuntime rt,
            Descriptor descriptor,
            ClassLoader classLoader,
            Path pluginDataFolder
    ) {
        this.rt = rt;
        this.descriptor = descriptor;
        this.classLoader = classLoader;
        this.pluginDataFolder = pluginDataFolder;
    }

    private YamlConfiguration loadTargetYaml(Path target, String targetPath) throws Exception {
        if (Files.exists(target)) {
            return YamlConfiguration.loadConfiguration(target.toFile());
        }

        var yml = new YamlConfiguration();
        if (rt == null) {
            return yml;
        }
        try (var input = rt.plugin().getResource(targetPath)) {
            if (input != null) {
                try (var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                    yml.load(reader);
                }
            }
        }
        return yml;
    }

    private boolean mergeYamlSection(
            ConfigurationSection source,
            YamlConfiguration destination,
            String prefix
    ) {
        boolean changed = false;
        for (var key : source.getKeys(false)) {
            var path = prefix.isEmpty()
                    ? key
                    : prefix + "." + key;
            var sourceSection = source.getConfigurationSection(key);
            if (sourceSection != null) {
                if (!destination.isConfigurationSection(path)) {
                    if (!destination.contains(path)) {
                        destination.createSection(path);
                        changed = true;
                    } else {
                        continue;
                    }
                }
                changed |= mergeYamlSection(sourceSection, destination, path);
            } else if (!destination.contains(path)) {
                destination.set(path, source.get(key));
                changed = true;
            }
        }
        return changed;
    }

    void installResource(String resourcePath, String targetPath) {
        remember(installedResources, targetPath);
        var target = resolvePluginDataTarget(targetPath);
        if (Files.exists(target)) {
            return;
        }

        try {
            Files.createDirectories(target.getParent());
            try (var input = openResource(resourcePath)) {
                Files.copy(input, target);
            }
            logInfo(
                    "[Extension] {} installed resource {} -> {}",
                    descriptor.getId(),
                    resourcePath,
                    targetPath
            );
        } catch (Exception ex) {
            throw new CiaExtensionLoadException(
                    "Failed to install resource " + resourcePath + " for extension "
                            + descriptor.getId(), ex
            );
        }
    }

    void mergeYamlResource(String resourcePath, String targetPath) {
        remember(mergedYamlResources, targetPath);
        var target = resolvePluginDataTarget(targetPath);
        try {
            Files.createDirectories(target.getParent());

            var source = new YamlConfiguration();
            try (
                    var input = openResource(resourcePath);
                    var reader = new InputStreamReader(input, StandardCharsets.UTF_8)
            ) {
                source.load(reader);
            }

            var destination = loadTargetYaml(target, targetPath);

            boolean changed = mergeYamlSection(source, destination, "");
            if (changed || !Files.exists(target)) {
                destination.save(target.toFile());
                logInfo(
                        "[Extension] {} merged YAML resource {} -> {}",
                        descriptor.getId(),
                        resourcePath,
                        targetPath
                );
            }
        } catch (Exception ex) {
            throw new CiaExtensionLoadException(
                    "Failed to merge YAML resource " + resourcePath + " for extension "
                            + descriptor.getId(), ex
            );
        }
    }

    void mergePropertiesResource(String resourcePath, String targetPath) {
        remember(mergedPropertiesResources, targetPath);
        var target = resolvePluginDataTarget(targetPath);
        try {
            Files.createDirectories(target.getParent());

            var source = new Properties();
            try (
                    var input = openResource(resourcePath);
                    var reader = new InputStreamReader(input, StandardCharsets.UTF_8)
            ) {
                source.load(reader);
            }

            var destination = loadTargetProperties(target, targetPath);

            boolean changed = false;
            for (var key : source.stringPropertyNames()) {
                if (!destination.containsKey(key)) {
                    destination.setProperty(key, source.getProperty(key));
                    changed = true;
                }
            }

            if (changed || !Files.exists(target)) {
                try (
                        var writer = new OutputStreamWriter(
                                Files.newOutputStream(target),
                                StandardCharsets.UTF_8
                        )
                ) {
                    destination.store(
                            writer,
                            "Generated by CreepersIArena extension " + descriptor.getId()
                    );
                }
                logInfo(
                        "[Extension] {} merged properties resource {} -> {}",
                        descriptor.getId(),
                        resourcePath,
                        targetPath
                );
            }
        } catch (Exception ex) {
            throw new CiaExtensionLoadException(
                    "Failed to merge properties resource " + resourcePath + " for extension "
                            + descriptor.getId(), ex
            );
        }
    }

    private Properties loadTargetProperties(Path target, String targetPath) throws Exception {
        var props = new Properties();
        if (Files.exists(target)) {
            try (var reader = Files.newBufferedReader(target, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
            return props;
        }

        if (rt == null) {
            return props;
        }
        try (var input = rt.plugin().getResource(targetPath)) {
            if (input != null) {
                try (var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                    props.load(reader);
                }
            }
        }
        return props;
    }

    ExtensionRegistrationSnapshot snapshot() {
        return new ExtensionRegistrationSnapshot(
                List.of(), List.of(), List.of(), List.of(),
                installedResources, mergedYamlResources, mergedPropertiesResources
        );
    }

    private void remember(List<String> values, String value) {
        if (!values.contains(value)) {
            values.add(value);
        }
    }

    private Path resolvePluginDataTarget(@NonNull String targetPath) {
        Objects.requireNonNull(targetPath, "targetPath is marked non-null but is null");
        var cleaned = targetPath.startsWith("/")
                ? targetPath.substring(1)
                : targetPath;
        var target = pluginDataFolder.resolve(cleaned).normalize();
        if (!target.startsWith(pluginDataFolder.normalize())) {
            throw new IllegalArgumentException(
                    "Extension resource target escapes plugin data folder: " + targetPath);
        }
        return target;
    }

    private InputStream openResource(String resourcePath) {
        var cleaned = resourcePath.startsWith("/")
                ? resourcePath.substring(1)
                : resourcePath;
        InputStream input;
        try {
            input = classLoader instanceof CiaExtensionClassLoader ciaClassLoader
                    ? ciaClassLoader.openLocalResource(cleaned)
                    : classLoader.getResourceAsStream(cleaned);
        } catch (Exception ex) {
            throw new CiaExtensionLoadException(
                    "Failed to open resource " + cleaned + " from extension " + descriptor.getId(), ex
            );
        }
        if (input == null) {
            throw new CiaExtensionLoadException(
                    "Extension " + descriptor.getId() + " does not contain resource " + cleaned
            );
        }
        return input;
    }

    private void logInfo(String message, Object... args) {
        Logger log = rt == null
                ? null
                : rt.log();
        if (log != null) {
            log.info(message, args);
        }
    }

}
