package top.ourisland.creepersiarena.core.extension.loading

import org.bukkit.plugin.Plugin
import org.slf4j.Logger
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.*

class BundledExtensionExtractor(
    private val plugin: Plugin,
    private val log: Logger
) {

    private val extensionsDirectory: Path

    private val cacheFile: Path

    init {

        val dataDir = plugin.dataFolder.toPath()
        this.extensionsDirectory = dataDir.resolve("extensions")
        this.cacheFile = dataDir.resolve("extension-cache").resolve(CACHE_FILE)
    }

    fun extractAll() {
        extract(DEFAULT_CONTENT_FILE)
    }

    private fun extract(fileName: String) {
        val resourcePath = "$BUNDLED_RESOURCE_ROOT/$fileName"
        try {
            plugin.getResource(resourcePath).use {
                if (it == null) {
                    log.warn(
                        "[Extension] Bundled extension resource not found: {}",
                        resourcePath,
                    )
                    return
                }
                val bundledBytes = it.readAllBytes()
                val bundledSha256 = sha256(bundledBytes)
                val destination = extensionsDirectory.resolve(fileName)
                val cache = loadCache()
                val cacheKey = "$fileName.sha256"
                val previousManagedSha256 = cache.getProperty(cacheKey)
                Files.createDirectories(extensionsDirectory)
                Files.createDirectories(cacheFile.parent)
                if (Files.exists(destination)) {
                    val existingSha256 = sha256(Files.readAllBytes(destination))
                    if (existingSha256 == bundledSha256) {
                        updateCache(cache, cacheKey, bundledSha256)
                        return
                    }
                    if (existingSha256 != previousManagedSha256) {
                        log.warn(
                            "[Extension] Bundled extension target {} already exists and is not " +
                                    "managed by this runtime; leaving it unchanged. Remove the " +
                                    "file to restore the bundled copy.",
                            destination.fileName,
                        )
                        return
                    }
                }
                Files.write(destination, bundledBytes)
                updateCache(cache, cacheKey, bundledSha256)
                log.info(
                    "[Extension] Extracted bundled extension {}",
                    destination.fileName,
                )
            }
        } catch (ex: IOException) {
            throw CiaExtensionLoadException("Failed to extract bundled extension $fileName", ex)
        }
    }

    private fun loadCache(): Properties {
        val props = Properties()
        if (!Files.isRegularFile(cacheFile)) {
            return props
        }
        Files.newInputStream(cacheFile).use { input ->
            props.load(input)
        }
        return props
    }

    private fun updateCache(
        cache: Properties,
        key: String,
        sha256: String
    ) {
        cache.setProperty(key, sha256)
        Files.createDirectories(cacheFile.parent)
        Files.newOutputStream(cacheFile).use { output ->
            cache.store(output, "CreepersIArena bundled extension cache")
        }
    }

    companion object {

        private const val BUNDLED_RESOURCE_ROOT: String = "META-INF/cia/bundled-extensions"

        private const val DEFAULT_CONTENT_FILE: String = "cia-default-content.cia.jar"

        private const val CACHE_FILE: String = "bundled-extensions.properties"

        private fun sha256(bytes: ByteArray): String {
            try {
                val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                return HexFormat.of().formatHex(digest)
            } catch (ex: Exception) {
                throw IllegalStateException("SHA-256 is unavailable", ex)
            }
        }
    }

}
