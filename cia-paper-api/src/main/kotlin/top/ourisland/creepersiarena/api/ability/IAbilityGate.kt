package top.ourisland.creepersiarena.api.ability

import org.bukkit.entity.Player

interface IAbilityGate {

    fun contextBuilder(
        player: Player?,
        reason: String?
    ): AbilityContext.Builder

    fun config(abilityId: AbilityId): IAbilityConfigView

    fun isEnabled(
        abilityId: AbilityId,
        player: Player?,
        reason: String?
    ): Boolean =
        isEnabled(
            abilityId,
            contextForPlayer(player, reason)
        )

    fun isEnabled(
        abilityId: AbilityId?,
        context: AbilityContext?
    ): Boolean

    fun contextForPlayer(
        player: Player?,
        reason: String?
    ): AbilityContext

    fun isEnabledForGame(
        abilityId: AbilityId,
        reason: String?
    ): Boolean =
        isEnabled(
            abilityId,
            contextForGame(reason)
        )

    fun contextForGame(reason: String?): AbilityContext

}
