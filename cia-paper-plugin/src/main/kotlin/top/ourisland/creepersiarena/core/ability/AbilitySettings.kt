package top.ourisland.creepersiarena.core.ability

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import top.ourisland.creepersiarena.api.ability.AbilityContext
import top.ourisland.creepersiarena.api.ability.AbilityDecision.*
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths
import top.ourisland.creepersiarena.core.config.model.detached
import top.ourisland.creepersiarena.core.config.readYaml
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.game.api.player.AbilityRule
import top.ourisland.creepersiarena.paper.adapter.BukkitAbilityConfigView
import java.nio.file.Path

internal class AbilitySettings private constructor(private val source: YamlConfiguration) {

    companion object {

        fun read(file: Path) =
            AbilitySettings(file.readYaml())

    }

    private val configuredIds by lazy {
        buildSet {
            val path = "game.abilities"
            val root = StrictConfig.section(
                source,
                path,
                path
            ) ?: return@buildSet
            root.getKeys(false).forEach {
                val namespacePath = "$path.$it"
                val section = requireNotNull(
                    StrictConfig.section(
                        root,
                        it,
                        namespacePath
                    )
                ) {
                    "Missing ability namespace section $namespacePath"
                }
                val namespace = try {
                    Namespace(it)
                } catch (failure: IllegalArgumentException) {
                    throw IllegalArgumentException(
                        "Invalid ability namespace at $namespacePath",
                        failure,
                    )
                }
                collectIds(namespace, section, "", this)
            }
        }
    }

    fun ids(registered: Collection<AbilityId>): List<AbilityId> =
        java.util.List.copyOf((configuredIds + registered).sortedBy { it.asString() })

    private fun collectIds(
        namespace: Namespace,
        section: ConfigurationSection,
        path: String,
        ids: MutableSet<AbilityId>,
    ) {
        if (path.isNotEmpty() && section.isAbility()) {
            try {
                ids.add(AbilityId.of(namespace, path))
            } catch (failure: IllegalArgumentException) {
                throw IllegalArgumentException(
                    "Invalid ability configuration path ${section.currentPath}",
                    failure,
                )
            }
            return
        }
        section.getKeys(false).forEach {
            val fullPath = "${section.currentPath}.$it"
            val child = requireNotNull(StrictConfig.section(section, it, fullPath)) {
                "Missing ability section at $fullPath"
            }
            collectIds(
                namespace,
                child,
                if (path.isEmpty()) it else "$path/$it",
                ids
            )
        }
    }

    private fun ConfigurationSection.isAbility() =
        contains("enabled") || contains("default-active") || isConfigurationSection("settings")

    private fun section(id: AbilityId): ConfigurationSection? {
        val path = "game.abilities.${CiaConfigPaths.section(id)}"
        return StrictConfig.section(source, path, path)
    }

    fun view(id: AbilityId) =
        BukkitAbilityConfigView(id, section(id)?.detached())

    fun rule(id: AbilityId, context: AbilityContext?, adminEnabled: Boolean): AbilityRule {
        val section = section(id) ?: return AbilityRule(DENY)
        val view = BukkitAbilityConfigView(id, section)
        if (!view.enabled(false) || !adminEnabled) return AbilityRule(DENY)

        var decision = if (view.defaultActive(false)) ALLOW else PASS
        var allowed: Set<String>? = null
        val paths = listOfNotNull(
            context?.modeId?.let { "modes.${CiaConfigPaths.section(it)}" },
            context?.arenaId?.let { "arenas.${it.value}" },
        )
        paths.forEach {
            val path = "${section.currentPath}.$it"
            val override = StrictConfig.section(
                section,
                it,
                path
            ) ?: return@forEach
            if ("enabled" in override) {
                if (!StrictConfig.bool(
                        override,
                        "enabled",
                        false,
                        "$path.enabled"
                    )
                ) {
                    return AbilityRule(DENY)
                }
                decision = ALLOW
            }
            val phases = StrictConfig.stringList(
                override,
                "phases",
                emptyList(),
                "$path.phases"
            )
            if (phases.isNotEmpty()) allowed = allowed?.intersect(phases.toSet()) ?: phases.toSet()
        }
        return AbilityRule(decision, allowed)
    }

}
