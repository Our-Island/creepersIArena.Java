package top.ourisland.creepersiarena.api.config

import org.bukkit.configuration.ConfigurationSection

fun interface IArenaConfigView {

    fun section(): ConfigurationSection?

    fun getList(key: String): List<*> =
        StrictConfig.list(
            section(),
            key,
            emptyList<Any>(),
            "arena.settings.$key"
        )

    fun getSection(key: String): ConfigurationSection? =
        StrictConfig.section(
            section(),
            key,
            "arena.settings.$key"
        )

    fun getInt(key: String, defaultValue: Int): Int =
        StrictConfig.integer(
            section(),
            key,
            defaultValue,
            "arena.settings.$key"
        )

    fun getLong(key: String, defaultValue: Long): Long =
        StrictConfig.longValue(
            section(),
            key,
            defaultValue,
            "arena.settings.$key"
        )

    fun getDouble(key: String, defaultValue: Double): Double =
        StrictConfig.decimal(
            section(),
            key,
            defaultValue,
            "arena.settings.$key"
        )

    fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        StrictConfig.bool(
            section(),
            key,
            defaultValue,
            "arena.settings.$key"
        )

    fun getString(key: String, defaultValue: String): String =
        StrictConfig.string(
            section(),
            key,
            defaultValue,
            "arena.settings.$key"
        ) ?: defaultValue

    companion object {

        @JvmField
        val EMPTY: IArenaConfigView = IArenaConfigView { null }

    }

}
