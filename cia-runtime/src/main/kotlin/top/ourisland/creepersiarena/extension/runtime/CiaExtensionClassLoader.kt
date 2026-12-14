package top.ourisland.creepersiarena.extension.runtime

import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLClassLoader

class CiaExtensionClassLoader(
    urls: Array<URL>,
    parent: ClassLoader
) : URLClassLoader(urls, parent) {

    @Throws(IOException::class)
    fun openLocalResource(name: String): InputStream? =
        findResource(name)?.openConnection()?.apply { useCaches = false }?.getInputStream()

    companion object {

        init {
            registerAsParallelCapable()
        }

    }

}
