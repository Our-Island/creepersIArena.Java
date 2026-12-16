package top.ourisland.creepersiarena.core.game.regeneration

import org.bukkit.configuration.ConfigurationSection
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.IAbilityConfigView
import top.ourisland.creepersiarena.api.config.StrictConfig

class RegenerationConfig(
    val requireInGame: Boolean,
    val stationaryHorizontalEpsilon: Double,
    val maxVerticalDelta: Double,
    val requireOnGround: Boolean,
    val clearEffectOnBreak: Boolean,
    stages: List<RegenerationStage>,
) {

    val stages: List<RegenerationStage>

    init {
        require(!(!stationaryHorizontalEpsilon.isFinite() || stationaryHorizontalEpsilon < 0.0)) {
            "$ROOT.stationary-horizontal-epsilon must be a finite value >= 0"
        }
        require(!(!maxVerticalDelta.isFinite() || maxVerticalDelta < 0.0)) {
            "$ROOT.max-vertical-delta must be a finite value >= 0"
        }
        require(stages.isNotEmpty()) {
            "$ROOT.stages must contain at least one stage"
        }
        this.stages = java.util.List.copyOf(stages)
    }

    companion object {

        private const val ROOT = "game.abilities.core.resting_regeneration.settings"

        private const val DEFAULT_CHIME_SOUND = "minecraft:block.note_block.chime"

        private const val DEFAULT_BEACON_SOUND = "minecraft:block.beacon.ambient"

        fun load(view: IAbilityConfigView?, logger: Logger): RegenerationConfig =
            fromSection(view?.settingsSection())

        fun defaults(): RegenerationConfig =
            RegenerationConfig(
                requireInGame = true,
                stationaryHorizontalEpsilon = 0.003,
                maxVerticalDelta = 0.08,
                requireOnGround = true,
                clearEffectOnBreak = true,
                stages = defaultStages()
            )

        fun fromSection(section: ConfigurationSection?): RegenerationConfig {
            val defaults = defaults()
            if (section == null) return defaults
            val stages = when {
                section.contains("stages") -> readStages(
                    StrictConfig.list(
                        section,
                        "stages",
                        emptyList<Any>(),
                        "$ROOT.stages"
                    ),
                )

                else -> defaults.stages
            }
            return RegenerationConfig(
                StrictConfig.bool(
                    section,
                    "require-in-game",
                    defaults.requireInGame,
                    "$ROOT.require-in-game",
                ),
                StrictConfig.decimal(
                    section,
                    "stationary-horizontal-epsilon",
                    defaults.stationaryHorizontalEpsilon,
                    "$ROOT.stationary-horizontal-epsilon",
                ),
                StrictConfig.decimal(
                    section,
                    "max-vertical-delta",
                    defaults.maxVerticalDelta,
                    "$ROOT.max-vertical-delta",
                ),
                StrictConfig.bool(
                    section,
                    "require-on-ground",
                    defaults.requireOnGround,
                    "$ROOT.require-on-ground",
                ),
                StrictConfig.bool(
                    section,
                    "clear-effect-on-break",
                    defaults.clearEffectOnBreak,
                    "$ROOT.clear-effect-on-break",
                ),
                stages,
            )
        }

        private fun defaultStages(): List<RegenerationStage> =
            listOf(
                RegenerationStage(20, 40, 0, DEFAULT_CHIME_SOUND, 20.0F, 0.2F),
                RegenerationStage(40, 40, 0, DEFAULT_CHIME_SOUND, 20.0F, 0.9F),
                RegenerationStage(60, 40, 1, DEFAULT_CHIME_SOUND, 20.0F, 1.2F),
                RegenerationStage(80, 40, 1, DEFAULT_BEACON_SOUND, 1.5F, 2.0F),
                RegenerationStage(105, 40, 2, DEFAULT_BEACON_SOUND, 1.25F, 2.0F),
                RegenerationStage(130, 40, 2, DEFAULT_BEACON_SOUND, 1.0F, 2.0F),
                RegenerationStage(155, 40, 3, DEFAULT_BEACON_SOUND, 0.75F, 2.0F),
                RegenerationStage(180, 60, 3, DEFAULT_BEACON_SOUND, 0.5F, 2.0F),
                RegenerationStage(210, 60, 4, DEFAULT_BEACON_SOUND, 0.4F, 2.0F),
                RegenerationStage(240, 60, 5, DEFAULT_BEACON_SOUND, 0.3F, 2.0F),
                RegenerationStage(270, 60, 6, DEFAULT_BEACON_SOUND, 0.25F, 2.0F),
                RegenerationStage(300, 60, 7, DEFAULT_BEACON_SOUND, 0.15F, 2.0F),
                RegenerationStage(330, 60, 8, DEFAULT_BEACON_SOUND, 0.1F, 2.0F),
            )

        private fun readStages(rawStages: List<*>): List<RegenerationStage> {
            if (rawStages.isEmpty()) {
                throw IllegalArgumentException("$ROOT.stages must contain at least one stage")
            }
            val out = ArrayList<RegenerationStage>(rawStages.size)
            val seenTicks = HashSet<Int>()
            for (index in rawStages.indices) {
                val item = rawStages[index]
                if (item !is Map<*, *>) {
                    throw invalid(index, "stage map", item)
                }
                val tick = requiredInt(item, "tick", index)
                val durationTicks = requiredInt(item, "duration-ticks", index)
                val amplifier = optionalInt(item, "amplifier", 0, index)
                val sound = optionalString(item, "sound", DEFAULT_BEACON_SOUND, index)
                val volume = (optionalDouble(item, "volume", 1.0, index)).toFloat()
                val pitch = (optionalDouble(item, "pitch", 1.0, index)).toFloat()
                if (tick <= 0) throw semantic(index, "tick must be positive")
                if (durationTicks <= 0) throw semantic(index, "duration-ticks must be positive")
                if (amplifier < 0) throw semantic(index, "amplifier must be >= 0")
                if (sound.isBlank()) throw semantic(index, "sound must not be blank")
                if (volume < 0.0F) throw semantic(index, "volume must be >= 0")
                if (pitch < 0.0F) throw semantic(index, "pitch must be >= 0")
                if (!seenTicks.add(tick)) throw semantic(index, "duplicate tick $tick")
                out.add(
                    RegenerationStage(tick, durationTicks, amplifier, sound, volume, pitch),
                )
            }
            out.sortBy { it.tick }
            return java.util.List.copyOf(out)
        }

        private fun requiredInt(
            map: Map<*, *>,
            key: String,
            index: Int
        ): Int {
            val value = map[key] ?: throw semantic(index, "$key is required")
            return integer(value, key, index)
        }

        private fun optionalInt(
            map: Map<*, *>,
            key: String,
            fallback: Int,
            index: Int
        ): Int {
            val value = map[key]
            return if (value == null) fallback else integer(value, key, index)
        }

        private fun integer(
            value: Any,
            key: String,
            index: Int
        ): Int {
            if (value is Byte || value is Short || value is Int) {
                return (value as Number).toInt()
            }
            if (value is Long && value in Int.MIN_VALUE..Int.MAX_VALUE) {
                return value.toInt()
            }
            throw invalid(index, "integer at $key", value)
        }

        private fun optionalDouble(
            map: Map<*, *>,
            key: String,
            fallback: Double,
            index: Int,
        ): Double {
            val value = map[key] ?: return fallback
            if (value is Number && value.toDouble().isFinite()) return value.toDouble()
            throw invalid(index, "finite number at $key", value)
        }

        private fun optionalString(
            map: Map<*, *>,
            key: String,
            fallback: String,
            index: Int,
        ): String {
            val value = map[key] ?: return fallback
            if (value is String) return value
            throw invalid(index, "string at $key", value)
        }

        private fun invalid(index: Int, expected: String, actual: Any?): IllegalArgumentException =
            IllegalArgumentException(
                "$ROOT.stages[$index] expected $expected, got " +
                        if (actual == null) "null" else "${actual.javaClass.simpleName} ($actual)",
            )

        private fun semantic(index: Int, message: String): IllegalArgumentException =
            IllegalArgumentException("$ROOT.stages[$index]: $message")

    }

}
