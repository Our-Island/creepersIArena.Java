package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.game.mutation.MutationTargetScope

internal data class AcceleratedTimeMutationConfig(
    val enabled: Boolean,
    val weight: Int,
    val durationTicks: Int,
    val tickRateMin: Double,
    val tickRateMax: Double,
    val serverGlobalTickRateEnabled: Boolean,
    val movementSpeedAdd: Double,
    val timeAddPerTargetPerTick: Long,
    val timeTargetScope: MutationTargetScope,
    val startDaylightCycle: Boolean,
    val resetDaylightCycle: Boolean,
    val resetTimeEnabled: Boolean,
    val resetTime: Long,
    val speedTargetScope: MutationTargetScope,
    val startSound: AcceleratedTimeSoundConfig,
    val endSound: AcceleratedTimeSoundConfig,
    val messages: AcceleratedTimeMessageSet,
) {

    init {
        require(weight >= 0) {
            "${PATH}.${"weight"} ${"must be >= 0"}, got $weight"
        }
        require(durationTicks > 0) {
            "${PATH}.${"duration-ticks"} ${"must be > 0"}, got $durationTicks"
        }
        require(!(!tickRateMin.isFinite() || tickRateMin < 20.0)) {
            "${PATH}.${"tick-rate-min"} ${"must be finite and >= 20"}, got $tickRateMin"
        }
        require(!(!tickRateMax.isFinite() || tickRateMax < tickRateMin)) {
            "${PATH}.${"tick-rate-max"} ${"must be finite and >= tick-rate-min"}, got $tickRateMax"
        }
        require(!(!movementSpeedAdd.isFinite() || movementSpeedAdd < 0.0)) {
            "${PATH}.${"movement-speed-add"} ${"must be finite and >= 0"}, got $movementSpeedAdd"
        }
        require(timeAddPerTargetPerTick >= 0L) {
            "${PATH}.${"time-add-per-target-per-tick"} ${"must be >= 0"}, got $timeAddPerTargetPerTick"
        }
    }

    companion object {

        private const val PATH = "game.mutations.cia.accelerated_time"

        fun fromSection(section: ConfigurationSection?): AcceleratedTimeMutationConfig {
            if (section == null) return defaults()
            val startDefaults = AcceleratedTimeSoundConfig.startDefault()
            val endDefaults = AcceleratedTimeSoundConfig.endDefault()
            val startSection = StrictConfig.section(
                section,
                "start-sound",
                "$PATH.start-sound"
            )
            val endSection = StrictConfig.section(
                section,
                "end-sound",
                "$PATH.end-sound"
            )
            return AcceleratedTimeMutationConfig(
                StrictConfig.bool(
                    section,
                    "enabled",
                    true,
                    "$PATH.enabled"
                ),
                StrictConfig.integer(
                    section,
                    "weight",
                    1,
                    "$PATH.weight"
                ),
                StrictConfig.integer(
                    section,
                    "duration-ticks",
                    9000,
                    "$PATH.duration-ticks",
                ),
                StrictConfig.decimal(
                    section,
                    "tick-rate-min",
                    34.0,
                    "$PATH.tick-rate-min"
                ),
                StrictConfig.decimal(
                    section,
                    "tick-rate-max",
                    58.0,
                    "$PATH.tick-rate-max"
                ),
                StrictConfig.bool(
                    section,
                    "server-global-tick-rate-enabled",
                    true,
                    "$PATH.server-global-tick-rate-enabled",
                ),
                StrictConfig.decimal(
                    section,
                    "movement-speed-add",
                    0.1,
                    "$PATH.movement-speed-add",
                ),
                StrictConfig.longValue(
                    section,
                    "time-add-per-target-per-tick",
                    8L,
                    "$PATH.time-add-per-target-per-tick",
                ),
                MutationTargetScope.fromConfig(
                    StrictConfig.string(
                        section,
                        "time-target-scope",
                        "ACTIVE_GAME_PLAYERS",
                        "$PATH.time-target-scope",
                    ),
                ),
                StrictConfig.bool(
                    section,
                    "start-daylight-cycle",
                    true,
                    "$PATH.start-daylight-cycle",
                ),
                StrictConfig.bool(
                    section,
                    "reset-daylight-cycle",
                    false,
                    "$PATH.reset-daylight-cycle",
                ),
                StrictConfig.bool(
                    section,
                    "reset-time-enabled",
                    true,
                    "$PATH.reset-time-enabled",
                ),
                StrictConfig.longValue(
                    section,
                    "reset-time",
                    6000L,
                    "$PATH.reset-time"
                ),
                MutationTargetScope.fromConfig(
                    StrictConfig.string(
                        section,
                        "speed-target-scope",
                        "ACTIVE_GAME_PLAYERS",
                        "$PATH.speed-target-scope",
                    ),
                ),
                AcceleratedTimeSoundConfig.fromSection(
                    startSection,
                    startDefaults,
                    "$PATH.start-sound"
                ),
                AcceleratedTimeSoundConfig.fromSection(
                    endSection,
                    endDefaults,
                    "$PATH.end-sound"
                ),
                AcceleratedTimeMessageSet.fromSection(section),
            )
        }

        fun defaults(): AcceleratedTimeMutationConfig {
            return AcceleratedTimeMutationConfig(
                enabled = true,
                weight = 1,
                durationTicks = 9000,
                tickRateMin = 34.0,
                tickRateMax = 58.0,
                serverGlobalTickRateEnabled = true,
                movementSpeedAdd = 0.1,
                timeAddPerTargetPerTick = 8L,
                timeTargetScope = MutationTargetScope.ACTIVE_GAME_PLAYERS,
                startDaylightCycle = true,
                resetDaylightCycle = false,
                resetTimeEnabled = true,
                resetTime = 6000L,
                speedTargetScope = MutationTargetScope.ACTIVE_GAME_PLAYERS,
                startSound = AcceleratedTimeSoundConfig.startDefault(),
                endSound = AcceleratedTimeSoundConfig.endDefault(),
                messages = AcceleratedTimeMessageSet.defaults(),
            )
        }

    }

}
