package top.ourisland.creepersiarena.core.game.mutation

import top.ourisland.creepersiarena.api.game.mutation.MutationId

data class MutationTriggerResult(
    val kind: Kind,
    val type: MutationId,
    val message: String,
) {

    enum class Kind {

        STARTED,
        CANCELLED,
        DISABLED,
        NO_ELIGIBLE_GAME,
        NO_EFFECT,
        FAILED

    }

    companion object {

        fun started(type: MutationId): MutationTriggerResult =
            MutationTriggerResult(Kind.STARTED, type, "Started mutation: $type")

        fun cancelled(type: MutationId): MutationTriggerResult =
            MutationTriggerResult(Kind.CANCELLED, type, "Cancelled mutation: $type")

        fun disabled(): MutationTriggerResult =
            MutationTriggerResult(Kind.DISABLED, MutationId.NONE, "Mutation is disabled.")

        fun noEligibleGame() =
            MutationTriggerResult(
                Kind.NO_ELIGIBLE_GAME,
                MutationId.NONE,
                "No eligible active game for mutation.",
            )

        fun noEffect() =
            MutationTriggerResult(
                Kind.NO_EFFECT,
                MutationId.NONE,
                "No enabled mutation effect is available.",
            )

        fun failed(type: MutationId?, message: String) =
            MutationTriggerResult(
                Kind.FAILED,
                type ?: MutationId.NONE,
                message,
            )

    }

}
