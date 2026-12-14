package top.ourisland.creepersiarena.api.game.mutation

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths

interface IMutationEffect {

    fun configKey(): String =
        CiaConfigPaths.section(type())

    fun type(): MutationId

    fun reload(
        effectSection: ConfigurationSection?,
        logger: Logger
    )

    fun canStart(context: MutationCandidateContext): Boolean =
        enabled()

    fun enabled(): Boolean

    fun weight(context: MutationCandidateContext): Int =
        1

    fun start(context: IMutationEffectContext): MutationStartResult

    fun tick(
        context: IMutationEffectContext,
        syntheticSteps: Int
    )

    fun reset(
        context: IMutationEffectContext,
        reason: Any,
        wasActive: Boolean
    )

    fun clearPlayer(player: Player) =
        Unit

    fun logicalScale(context: IMutationEffectContext): Double =
        1.0

    fun status(context: IMutationEffectContext): String =
        ""

}
