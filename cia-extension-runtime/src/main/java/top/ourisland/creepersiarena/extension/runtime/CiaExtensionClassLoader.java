package top.ourisland.creepersiarena.extension.runtime;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import lombok.NonNull;

public final class CiaExtensionClassLoader extends URLClassLoader {

    static {
        registerAsParallelCapable();
    }

    public CiaExtensionClassLoader(
            @NonNull URL[] urls,
            @NonNull ClassLoader parent
    ) {
        super(urls, parent);
    }

    /**
     * Opens a resource from this extension jar/directory only.
     *
     * <p>{@link ClassLoader#getResourceAsStream(String)} is parent-first, which is correct for
     * shared API classes but wrong for extension-owned resources such as
     * {@code lang/en_us.properties}: core can contain a resource with the same path. Resource
     * installation and merge operations must therefore read the extension copy first.
     */
    public InputStream openLocalResource(String name) throws IOException {
        var resource = findResource(name);
        if (resource == null) {
            return null;
        }
        var connection = resource.openConnection();
        connection.setUseCaches(false);
        return connection.getInputStream();
    }

}
