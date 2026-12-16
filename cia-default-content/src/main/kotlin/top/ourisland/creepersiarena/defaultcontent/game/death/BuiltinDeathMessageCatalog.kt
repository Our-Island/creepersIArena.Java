package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.configuration.file.YamlConfiguration
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import java.nio.file.Files
import java.nio.file.Path

internal class BuiltinDeathMessageCatalog private constructor(
    private val namedLabels: Map<String, LabelEntry>,
    private val messages: Map<DeathCauseId, MessagePool>,
) {

    fun label(label: DeathMessageLabel): LabelEntry =
        namedLabel(label.name, null)

    fun namedLabel(key: String, fallbackText: String?): LabelEntry {
        val normalized = key.lowercase()
        return namedLabels[normalized] ?: LabelEntry(
            fallbackText ?: normalized,
            "gray"
        )
    }

    fun templates(causeId: DeathCauseId, hasKiller: Boolean): List<String> {
        val pool = messages[causeId] ?: messages[GENERIC_KEY] ?: return fallbackTemplates(hasKiller)
        val preferred = if (hasKiller) pool.killer else pool.solo
        val other = if (hasKiller) pool.solo else pool.killer
        return preferred.ifEmpty { other }.ifEmpty { fallbackTemplates(hasKiller) }
    }

    data class LabelEntry(
        val text: String,
        val color: String
    )

    private data class MessagePool(
        val killer: List<String>,
        val solo: List<String>
    )

    companion object {

        private const val RESOURCE_PATH = "default-content/death-messages.yml"

        private val GENERIC_KEY: DeathCauseId = StandardDeathCauses.GENERIC

        private val REQUIRED_STANDARD_CAUSES: List<DeathCauseId> = listOf(
            StandardDeathCauses.GENERIC,
            StandardDeathCauses.CONTACT,
            StandardDeathCauses.DIRECT_HIT,
            StandardDeathCauses.VOID,
            StandardDeathCauses.FIRE,
            StandardDeathCauses.FALL,
            StandardDeathCauses.DROWNING,
        )

        private val COLORS: Set<String> = setOf(
            "black",
            "dark_blue",
            "dark_green",
            "dark_aqua",
            "dark_red",
            "dark_purple",
            "gold",
            "gray",
            "dark_gray",
            "blue",
            "green",
            "aqua",
            "red",
            "light_purple",
            "yellow",
            "white",
        )

        fun load(file: Path?, classLoader: ClassLoader): BuiltinDeathMessageCatalog {
            val yaml = loadYaml(file, classLoader)
            return BuiltinDeathMessageCatalog(loadNamedLabels(yaml), loadMessages(yaml))
        }

        private fun loadYaml(file: Path?, classLoader: ClassLoader): YamlConfiguration {
            val yaml = YamlConfiguration()
            try {
                if (file != null && Files.exists(file)) {
                    yaml.load(file.toFile())
                    return yaml
                }
                val input = checkNotNull(classLoader.getResourceAsStream(RESOURCE_PATH)) {
                    "Missing bundled death-message resource $RESOURCE_PATH"
                }
                input.bufferedReader().use { yaml.load(it) }
                return yaml
            } catch (exception: Exception) {
                throw IllegalStateException(
                    "Failed to load death messages from " + (file ?: RESOURCE_PATH),
                    exception,
                )
            }
        }

        private fun loadNamedLabels(yaml: YamlConfiguration): Map<String, LabelEntry> {
            val section = StrictConfig.section(yaml, "labels", "labels")
                ?: throw IllegalArgumentException("Missing required configuration section labels")
            return section.getKeys(false).associateWith {
                val path = "labels.$it"
                require(it == it.lowercase()) { "Invalid label id at $path: expected lowercase id" }
                val label = StrictConfig.section(section, it, path)
                    ?: throw IllegalArgumentException("Missing label section at $path")
                val text = StrictConfig.string(
                    label,
                    "text",
                    it,
                    "$path.text"
                )
                val color = StrictConfig.string(
                    label,
                    "color",
                    "gray",
                    "$path.color"
                )
                require(color in COLORS) { "Invalid value at $path.color: unknown named color $color" }
                LabelEntry(text ?: it, color ?: "gray")
            }
        }

        private fun loadMessages(yaml: YamlConfiguration): Map<DeathCauseId, MessagePool> {
            val section = StrictConfig.section(
                yaml,
                "messages",
                "messages"
            ) ?: throw IllegalArgumentException("Missing required configuration section messages")
            return buildMap {
                for (rawId in section.getKeys(false)) {
                    val causeId = DeathCauseId.parse(rawId)
                    val path = "messages.$rawId"
                    val messageSection = StrictConfig.section(
                        section,
                        rawId,
                        path
                    ) ?: throw IllegalArgumentException("Missing message section at $path")
                    val killer =
                        StrictConfig.stringList(
                            messageSection,
                            "killer",
                            emptyList(),
                            "$path.killer"
                        )
                    val solo = StrictConfig.stringList(
                        messageSection,
                        "solo",
                        emptyList(),
                        "$path.solo"
                    )
                    require(killer.isNotEmpty() || solo.isNotEmpty()) {
                        "Message pool at $path must contain killer or solo templates"
                    }
                    val previous = put(causeId, MessagePool(killer, solo))
                    require(previous == null) { "Duplicate death-message id $causeId" }
                }
                val missing = REQUIRED_STANDARD_CAUSES.filterNot(::containsKey)
                require(missing.isEmpty()) {
                    "Missing required standard death-message pools: ${missing.joinToString { it.asString() }}"
                }
            }
        }

        private fun fallbackTemplates(hasKiller: Boolean): List<String> =
            listOf(
                when {
                    hasKiller -> "{label}{victim} 被 {killer} 击败了"
                    else -> "{death}{victim} 倒下了"
                }
            )

    }

}
