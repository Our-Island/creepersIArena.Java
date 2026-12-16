package top.ourisland.creepersiarena.core.game.regeneration

data class RegenerationStage(
    val tick: Int,
    val durationTicks: Int,
    val amplifier: Int,
    val sound: String,
    val volume: Float,
    val pitch: Float,
)
