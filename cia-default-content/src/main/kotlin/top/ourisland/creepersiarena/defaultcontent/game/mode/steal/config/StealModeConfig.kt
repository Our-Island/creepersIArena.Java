package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config

import top.ourisland.creepersiarena.api.config.IGameConfigView
import top.ourisland.creepersiarena.defaultcontent.DefaultModeIds
import top.ourisland.creepersiarena.game.api.GameModeId

internal data class StealModeConfig(
    val minPlayerToStart: Int,
    val dynamicReadyRequirement: Boolean,
    val startCountdownSeconds: Int,
    val spectatorTourSeconds: Int,
    val chooseJobSeconds: Int,
    val totalRound: Int,
    val timePerRoundSeconds: Int,
    val targetMineCount: Int,
    val scoreToWin: Int,
    val roundCelebrationSeconds: Int,
    val gameEndCelebrationSeconds: Int,
    val mineCooldownSeconds: Int,
    val allowLobbyJobSelection: Boolean,
    val allowRespawnJobSelection: Boolean,
) {

    init {
        requireAtLeast(
            minPlayerToStart,
            1,
            "min-player-to-start"
        )
        requireAtLeast(
            startCountdownSeconds,
            1,
            "start-countdown"
        )
        requireAtLeast(
            spectatorTourSeconds,
            1,
            "spectator-tour-time"
        )
        requireAtLeast(
            chooseJobSeconds,
            1,
            "choose-job-time"
        )
        requireAtLeast(
            totalRound,
            1,
            "total-round"
        )
        requireAtLeast(
            timePerRoundSeconds,
            1,
            "time-per-round"
        )
        requireAtLeast(
            targetMineCount,
            1,
            "target-mine-count"
        )
        requireAtLeast(
            scoreToWin,
            1,
            "score-to-win"
        )
        requireAtLeast(
            roundCelebrationSeconds,
            1,
            "round-celebration-time"
        )
        requireAtLeast(
            gameEndCelebrationSeconds,
            1,
            "game-end-celebration-time",
        )
        requireAtLeast(
            mineCooldownSeconds,
            0,
            "mine-cooldown-seconds"
        )
    }

    fun requiredReadyPlayers(population: Int): Int {
        val minimum = maxOf(2, minPlayerToStart)
        if (!dynamicReadyRequirement)
            return minimum

        val threshold = when {
            population <= 0 -> minPlayerToStart
            population <= 2 -> 2
            population <= 5 -> 3
            population <= 7 -> 4
            population <= 9 -> 5
            else -> 6
        }
        return maxOf(minimum, threshold)
    }

    companion object {

        private val MODE: GameModeId = DefaultModeIds.STEAL

        private const val MODE_PATH = "game.modes.cia.steal"

        private fun requireAtLeast(
            value: Int,
            minimum: Int,
            key: String
        ) {
            require(value >= minimum) { "$MODE_PATH.$key must be >= $minimum, got $value" }
        }

        fun from(config: IGameConfigView?): StealModeConfig =
            StealModeConfig(
                minPlayerToStart = intValue(config, "min-player-to-start", 2),
                dynamicReadyRequirement = boolValue(config, "dynamic-ready-requirement", true),
                startCountdownSeconds = intValue(config, "start-countdown", 15),
                spectatorTourSeconds = intValue(config, "spectator-tour-time", 11),
                chooseJobSeconds = intValue(config, "choose-job-time", 10),
                totalRound = intValue(config, "total-round", 7),
                timePerRoundSeconds = intValue(config, "time-per-round", 180),
                targetMineCount = intValue(config, "target-mine-count", 10),
                scoreToWin = intValue(config, "score-to-win", 4),
                roundCelebrationSeconds = intValue(config, "round-celebration-time", 5),
                gameEndCelebrationSeconds = intValue(config, "game-end-celebration-time", 10),
                mineCooldownSeconds = intValue(config, "mine-cooldown-seconds", 3),
                allowLobbyJobSelection = boolValue(config, "allow-lobby-job-selection", false),
                allowRespawnJobSelection = boolValue(config, "allow-respawn-job-selection", false),
            )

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

    }

}
