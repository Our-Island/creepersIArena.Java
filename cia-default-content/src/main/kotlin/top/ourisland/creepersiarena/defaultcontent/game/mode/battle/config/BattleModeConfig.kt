package top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config

import org.bukkit.configuration.ConfigurationSection
import top.ourisland.creepersiarena.api.config.IGameConfigView
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds
import top.ourisland.creepersiarena.game.api.GameModeId

internal class BattleModeConfig(
    val singleGameTimeSeconds: Int,
    val respawnTimeSeconds: Int,
    val maxTeam: Int,
    val teamAutoBalancing: Boolean,
    val forceBalancing: Boolean,
    val mapProgressTarget: Int,
    val entranceEnabled: Boolean,
    killProgress: Map<String, Int?>?,
) {

    private val progress: List<Pair<IntRange, Int>>

    init {
        requireAtLeast(singleGameTimeSeconds, 0, "single-game-time")
        requireAtLeast(respawnTimeSeconds, 0, "respawn-time")
        requireAtLeast(maxTeam, 1, "max-team")
        requireAtLeast(mapProgressTarget, 1, "map-progress-target")
        val entries = killProgress ?: DEFAULT_KILL_PROGRESS
        require(entries.isNotEmpty()) { "$MODE_PATH.kill-progress must not be empty" }
        progress = entries.map { (key, value) ->
            val range = parsePopulationExpression(key)
            require(value != null && value > 0) { "$MODE_PATH.kill-progress.$key must be positive" }
            range to value
        }
    }

    fun killProgressForPopulation(population: Int): Int {
        val players = maxOf(1, population)
        return progress.firstOrNull { players in it.first }?.second
            ?: if (players >= 15) 20 else 100
    }

    companion object {

        private val MODE: GameModeId = DefaultModeIds.BATTLE

        private const val MODE_PATH = "game.modes.cia.battle"

        private val DEFAULT_KILL_PROGRESS: Map<String, Int> = mapOf(
            "1-2" to 100,
            "3-4" to 75,
            "5-7" to 60,
            "8-10" to 45,
            "11-14" to 30,
            "15+" to 20,
        )

        private fun requireAtLeast(value: Int, minimum: Int, key: String) {
            require(value >= minimum) { "$MODE_PATH.$key must be >= $minimum, got $value" }
        }

        private fun parsePopulationExpression(expression: String): IntRange {
            require(expression.isNotBlank()) { "$MODE_PATH.kill-progress contains a blank population range" }
            val trimmed = expression.trim()
            try {
                if (trimmed.endsWith("+")) {
                    val minimum = trimmed.dropLast(1).toInt()
                    if (minimum <= 0)
                        throw NumberFormatException("minimum must be positive")

                    return minimum..Int.MAX_VALUE
                }
                val dash = trimmed.indexOf('-')
                if (dash >= 0) {
                    if (dash != trimmed.lastIndexOf('-'))
                        throw NumberFormatException("multiple separators")

                    val minimum = trimmed.take(dash).toInt()
                    val maximum = trimmed.substring(dash + 1).toInt()
                    if (minimum !in 1..maximum)
                        throw NumberFormatException("invalid range bounds")

                    return minimum..maximum
                }

                val exact = trimmed.toInt()
                if (exact <= 0)
                    throw NumberFormatException("population must be positive")

                return exact..exact
            } catch (exception: NumberFormatException) {
                throw IllegalArgumentException(
                    "Invalid population range at $MODE_PATH.kill-progress: '$expression'",
                    exception,
                )
            }
        }

        fun from(config: IGameConfigView?): BattleModeConfig {
            val section = config?.modeSection(MODE)
            return BattleModeConfig(
                singleGameTimeSeconds = intValue(config, "single-game-time", 600),
                respawnTimeSeconds = intValue(config, "respawn-time", 8),
                maxTeam = intValue(config, "max-team", 4),
                teamAutoBalancing = boolValue(config, "team-auto-balancing", true),
                forceBalancing = boolValue(config, "force-balancing", false),
                mapProgressTarget = intValue(config, "map-progress-target", 4000),
                entranceEnabled = boolValue(config, "entrance-enabled", true),
                killProgress = killProgress(section),
            )
        }

        private fun intValue(
            config: IGameConfigView?,
            key: String,
            defaultValue: Int
        ): Int =
            config?.modeInt(MODE, key, defaultValue) ?: defaultValue

        private fun boolValue(
            config: IGameConfigView?,
            key: String,
            defaultValue: Boolean,
        ): Boolean =
            config?.modeBoolean(MODE, key, defaultValue) ?: defaultValue

        private fun killProgress(section: ConfigurationSection?): Map<String, Int> {
            val progress = StrictConfig.section(
                section,
                "kill-progress",
                "$MODE_PATH.kill-progress"
            ) ?: return DEFAULT_KILL_PROGRESS
            val keys = progress.getKeys(false)
            require(keys.isNotEmpty()) { "$MODE_PATH.kill-progress must not be empty" }
            return keys.associateWith {
                StrictConfig.integer(
                    progress,
                    it,
                    0,
                    "$MODE_PATH.kill-progress.$it"
                )
            }
        }

    }

}
