package top.ourisland.creepersiarena.api.game.mutation

@ConsistentCopyVisibility
data class MutationStartResult private constructor(val durationTicks: Int) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(durationTicks: Int): MutationStartResult =
            MutationStartResult(durationTicks.coerceAtLeast(1))

    }

}
