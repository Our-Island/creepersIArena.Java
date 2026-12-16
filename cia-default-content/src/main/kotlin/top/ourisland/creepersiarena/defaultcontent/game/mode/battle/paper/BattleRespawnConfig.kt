package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.paper

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.StrictConfig

internal data class RecoveryConfig(
    val startHealth: Double,
    val fullHealth: Double,
    val healthStepPerSecond: Double,
    val resistanceDurationTicks: Int,
    val resistanceAmplifier: Int,
    val healAmplifier: Int,
) {

    companion object {

        fun fromSection(section: ConfigurationSection?): RecoveryConfig {
            val startHealth = positive(
                section,
                "start-health",
                4.0,
                "$RECOVERY_PATH.start-health",
            )
            val fullHealth = positive(
                section,
                "full-health",
                20.0,
                "$RECOVERY_PATH.full-health",
            )
            require(!(fullHealth < startHealth)) {
                "Invalid value at $RECOVERY_PATH.full-health: expected >= start-health"
            }
            val resistance = sub(
                section,
                "resistance",
                "$RECOVERY_PATH.resistance"
            )
            val instantHealth = sub(
                section,
                "instant-health",
                "$RECOVERY_PATH.instant-health",
            )
            val healAmplifier = StrictConfig.integer(
                instantHealth,
                "amplifier",
                0,
                "$RECOVERY_PATH.instant-health.amplifier",
            )
            require(healAmplifier >= -1) {
                "Invalid value at $RECOVERY_PATH.instant-health.amplifier: expected >= -1"
            }
            return RecoveryConfig(
                startHealth,
                fullHealth,
                positive(
                    section,
                    "health-step-per-second",
                    2.0,
                    "$RECOVERY_PATH.health-step-per-second",
                ),
                nonNegative(
                    resistance,
                    "duration-ticks",
                    40,
                    "$RECOVERY_PATH.resistance.duration-ticks",
                ),
                nonNegative(
                    resistance,
                    "amplifier",
                    5,
                    "$RECOVERY_PATH.resistance.amplifier",
                ),
                healAmplifier,
            )
        }

    }

}

internal data class VisualConfig(
    val startSound: SoundConfig,
    val ambientSound: SoundConfig,
    val stepSound: SoundConfig,
) {

    companion object {

        fun fromSection(section: ConfigurationSection?): VisualConfig {
            return VisualConfig(
                SoundConfig.fromSection(
                    sub(section, "start-sound", "$VISUALS_PATH.start-sound"),
                    "$VISUALS_PATH.start-sound",
                    "minecraft:entity.wither.spawn",
                    1.0F,
                    1.5F,
                ),
                SoundConfig.fromSection(
                    sub(
                        section,
                        "ambient-sound",
                        "$VISUALS_PATH.ambient-sound",
                    ),
                    "$VISUALS_PATH.ambient-sound",
                    "minecraft:block.beacon.ambient",
                    10.0F,
                    0.1F,
                ),
                SoundConfig.fromSection(
                    sub(
                        section,
                        "step-sound",
                        "$VISUALS_PATH.step-sound"
                    ),
                    "$VISUALS_PATH.step-sound",
                    "minecraft:item.lead.tied",
                    1.0F,
                    0.0F,
                ),
            )
        }

    }

}

internal data class SoundConfig(
    val sound: String,
    val volume: Float,
    val pitch: Float
) {

    companion object {

        fun fromSection(
            section: ConfigurationSection?,
            path: String,
            fallbackSound: String,
            fallbackVolume: Float,
            fallbackPitch: Float,
        ): SoundConfig {
            val sound = StrictConfig.string(
                section,
                "sound",
                fallbackSound,
                "$path.sound"
            )
            require(!(sound.isNullOrBlank() || !sound.matches(Regex("[a-z0-9._-]+:[a-z0-9_./-]+")))) {
                "Invalid value at $path.sound: expected namespaced sound id"
            }
            val volume = StrictConfig.decimal(
                section,
                "volume",
                fallbackVolume.toDouble(),
                "$path.volume"
            )
            require(!(volume < 0.0)) {
                "Invalid value at $path.volume: expected >= 0"
            }
            val pitch = StrictConfig.decimal(
                section,
                "pitch",
                fallbackPitch.toDouble(),
                "$path.pitch"
            )
            require(pitch in 0.0..2.0) {
                "Invalid value at $path.pitch: expected 0..2"
            }
            return SoundConfig(
                sound,
                volume.toFloat(),
                pitch.toFloat()
            )
        }

    }

}

private const val RECOVERY_PATH = "game.abilities.cia.battle_respawn_recovery.settings"
private const val VISUALS_PATH = "game.abilities.cia.battle_respawn_visuals.settings"

private fun sub(
    section: ConfigurationSection?,
    key: String,
    path: String,
): ConfigurationSection? =
    StrictConfig.section(
        section,
        key,
        path
    )

private fun positive(
    section: ConfigurationSection?,
    key: String,
    fallback: Double,
    path: String,
): Double {
    val value = StrictConfig.decimal(
        section,
        key,
        fallback,
        path
    )
    require(!(value <= 0.0)) { "Invalid value at $path: expected > 0" }
    return value
}

private fun nonNegative(
    section: ConfigurationSection?,
    key: String,
    fallback: Int,
    path: String,
): Int {
    val value = StrictConfig.integer(
        section,
        key,
        fallback,
        path
    )
    require(value >= 0) { "Invalid value at $path: expected >= 0" }
    return value
}
