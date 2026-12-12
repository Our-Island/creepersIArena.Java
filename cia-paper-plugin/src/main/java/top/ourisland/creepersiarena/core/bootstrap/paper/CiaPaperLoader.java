package top.ourisland.creepersiarena.core.bootstrap.paper;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.RemoteRepository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.jspecify.annotations.NonNull;

/**
 * Paper Plugin loader entrypoint.
 * <p>
 * Runtime libraries that are not shaded into the plugin jar are resolved here before core classes
 * need them.
 */
@SuppressWarnings({"UnstableApiUsage", "unused"})
public final class CiaPaperLoader implements PluginLoader {

    @Override
    public void classloader(@NonNull PluginClasspathBuilder classpathBuilder) {
        final var resolver = new MavenLibraryResolver();

        resolver.addRepository(new RemoteRepository.Builder(
                "central",
                "default",
                MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR
        ).build());

        var metadata = Objects.requireNonNull(
                CiaPaperLoader.class.getResourceAsStream("/META-INF/cia/libraries.txt")
        );
        try (
                var reader = new BufferedReader(new InputStreamReader(
                        metadata,
                        StandardCharsets.UTF_8
                ))
        ) {
            for (String line; (line = reader.readLine()) != null; ) {
                if (!line.isBlank()) {
                    resolver.addDependency(new Dependency(new DefaultArtifact(line), null));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read plugin library metadata", e);
        }

        classpathBuilder.addLibrary(resolver);
    }

}
