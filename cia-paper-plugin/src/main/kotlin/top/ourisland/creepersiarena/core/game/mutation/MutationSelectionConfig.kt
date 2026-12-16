package top.ourisland.creepersiarena.core.game.mutation

data class MutationSelectionConfig(
    val onlineRollMin: Int,
    val onlineRollMax: Int,
    val offlineRollMin: Int,
    val offlineRollMax: Int,
    val startMinInclusive: Int,
) {

    init {
        require(onlineRollMax >= onlineRollMin) { "online-roll-max must be >= online-roll-min" }
        require(offlineRollMax >= offlineRollMin) { "offline-roll-max must be >= offline-roll-min" }
        require(startMinInclusive >= 0) { "start-min-inclusive must be >= 0" }
    }

    companion object {

        fun defaults(): MutationSelectionConfig =
            MutationSelectionConfig(
                -5,
                10,
                -5,
                0,
                1
            )

    }

}
