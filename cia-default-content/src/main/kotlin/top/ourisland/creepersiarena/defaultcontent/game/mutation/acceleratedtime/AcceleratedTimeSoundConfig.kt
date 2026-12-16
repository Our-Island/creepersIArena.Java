package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.StrictConfig

internal data class AcceleratedTimeSoundConfig(
    val sound: String,
    val volume: Float,
    val pitch: Float
) {

    init {
        require(sound.isNotBlank()) {
            "Accelerated-time sound id must not be blank"
        }
        require(!(!volume.isFinite() || volume < 0.0F)) {
            "Accelerated-time sound volume must be finite and >= 0: $volume"
        }
        require(!(!pitch.isFinite() || pitch <= 0.0F)) {
            "Accelerated-time sound pitch must be finite and > 0: $pitch"
        }
    }

    companion object {

        fun startDefault(): AcceleratedTimeSoundConfig =
            AcceleratedTimeSoundConfig(
                "minecraft:block.beacon.activate",
                1.0F,
                0.8F
            )

        fun endDefault(): AcceleratedTimeSoundConfig =
            AcceleratedTimeSoundConfig(
                "minecraft:block.beacon.deactivate",
                1.0F,
                0.8F
            )

        fun fromSection(
            section: ConfigurationSection?,
            defaults: AcceleratedTimeSoundConfig,
            path: String,
        ): AcceleratedTimeSoundConfig =
            when (section) {
                null -> defaults
                else -> AcceleratedTimeSoundConfig(
                    StrictConfig.string(
                        section,
                        "sound",
                        defaults.sound,
                        "$path.sound"
                    ) ?: defaults.sound,
                    StrictConfig.decimal(
                        section,
                        "volume",
                        defaults.volume.toDouble(),
                        "$path.volume"
                    ).toFloat(),
                    StrictConfig.decimal(
                        section,
                        "pitch",
                        defaults.pitch.toDouble(),
                        "$path.pitch"
                    ).toFloat(),
                )
            }

    }

}
