package top.ourisland.creepersiarena.core.config

import org.slf4j.Logger
import java.nio.file.Files
import java.nio.file.Path
import java.text.MessageFormat
import java.util.*

class Translations(
    private val directory: Path,
    private val log: Logger,
    language: String,
) {

    @Volatile
    private var bundle = load(language)

    operator fun get(key: String): String? =
        bundle.run { if (containsKey(key)) getString(key) else null }

    fun message(key: String, vararg arguments: Any?): String = bundle.run {
        val pattern = getString(key)
        val text = if (arguments.isEmpty()) pattern else MessageFormat.format(pattern, *arguments)
        getString("cia.prefix") + text
    }

    fun checkpoint(): () -> Unit {
        val previous = bundle
        return { bundle = previous }
    }

    fun reload(language: String) {
        bundle = load(language)
    }

    private fun load(language: String): ResourceBundle = try {
        read(language)
    } catch (_: Exception) {
        log.warn("[I18n] Failed to load language '{}', fallback to en_us", language)
        read("en_us")
    }

    private fun read(language: String): ResourceBundle {
        val path = directory.resolve("lang").resolve("$language.properties")
        if (!Files.isRegularFile(path)) return ResourceBundle.getBundle("lang/$language")
        return Files.newBufferedReader(path).use { PropertyResourceBundle(it) }
    }

}
