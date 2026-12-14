package top.ourisland.creepersiarena.api.config

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths
import top.ourisland.creepersiarena.game.api.GameModeId

interface IGameConfigView {

    fun isModeDisabled(modeId: GameModeId): Boolean

    fun leaveDelaySeconds(): Int

    fun modeSection(modeId: GameModeId): ConfigurationSection?

    private fun modePath(modeId: GameModeId, key: String) =
        "game.modes.${CiaConfigPaths.section(modeId)}.$key"

    fun modeInt(
        modeId: GameModeId,
        key: String,
        defaultValue: Int
    ): Int =
        StrictConfig.integer(
            modeSection(modeId),
            key,
            defaultValue,
            modePath(modeId, key)
        )

    fun modeLong(
        modeId: GameModeId,
        key: String,
        defaultValue: Long
    ): Long =
        StrictConfig.longValue(
            modeSection(modeId),
            key,
            defaultValue,
            modePath(modeId, key)
        )

    fun modeDouble(
        modeId: GameModeId,
        key: String,
        defaultValue: Double
    ): Double =
        StrictConfig.decimal(
            modeSection(modeId),
            key,
            defaultValue,
            modePath(modeId, key)
        )

    fun modeBoolean(
        modeId: GameModeId,
        key: String,
        defaultValue: Boolean
    ): Boolean =
        StrictConfig.bool(
            modeSection(modeId),
            key,
            defaultValue,
            modePath(modeId, key)
        )

}
