package top.ourisland.creepersiarena.api.ability

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.StrictConfig

@Suppress("INAPPLICABLE_JVM_NAME")
interface IAbilityConfigView {

    @get:JvmName("id")
    val id: AbilityId

    @get:JvmName("section")
    val section: ConfigurationSection?

    fun exists(): Boolean

    fun settingsSection(): ConfigurationSection?

    private fun path(child: String): String {
        val base = section?.currentPath?.takeIf { it.isNotBlank() } ?: "ability.${id.asString()}"
        return "$base.$child"
    }

    fun enabled(defaultValue: Boolean): Boolean =
        StrictConfig.bool(
            section,
            "enabled",
            defaultValue,
            path("enabled")
        )

    fun defaultActive(defaultValue: Boolean): Boolean =
        StrictConfig.bool(
            section,
            "default-active",
            defaultValue,
            path("default-active")
        )

    fun getStringList(path: String): List<String> =
        StrictConfig.stringList(
            section,
            path,
            emptyList(),
            path(path)
        )

    fun getInt(path: String, defaultValue: Int): Int =
        StrictConfig.integer(
            section,
            path,
            defaultValue,
            path(path)
        )

    fun getLong(path: String, defaultValue: Long): Long =
        StrictConfig.longValue(
            section,
            path,
            defaultValue,
            path(path)
        )

    fun getDouble(path: String, defaultValue: Double): Double =
        StrictConfig.decimal(
            section,
            path,
            defaultValue,
            path(path)
        )

    fun getBoolean(path: String, defaultValue: Boolean): Boolean =
        StrictConfig.bool(
            section,
            path,
            defaultValue,
            path(path)
        )

    fun getString(path: String, defaultValue: String): String =
        StrictConfig.string(
            section,
            path,
            defaultValue,
            path(path)
        ) ?: defaultValue

}
