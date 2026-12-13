package top.ourisland.creepersiarena.core.ability

import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.AbilityContext
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.core.game.ModeView
import java.util.function.Supplier

class AbilityContextFactory(
    private val logger: Logger,
    private val modeView: Supplier<ModeView?>,
) {

    fun builder(player: Player?, reason: String?): AbilityContext.Builder {
        val manager = modeView.get()
        val builder = AbilityContext.builder()
                .runtime(manager?.runtime())
                .game(manager?.active())
                .player(player)
                .reason(reason)
        if (manager == null)
            return builder

        manager.modePolicies().forEach {
            try {
                it.contributeAbilityContext(builder)
            } catch (failure: Throwable) {
                logger.warn(
                    "[Ability] mode context contribution failed: {}",
                    failure.message,
                    failure
                )
            }
        }
        return builder
    }

    fun forPlayer(player: Player?, reason: String?): AbilityContext =
        builder(player, reason).build()

    fun forGame(reason: String?): AbilityContext =
        forPlayer(null, reason)

}

class AbilityGate(
    private val abilities: AbilityService,
    private val contexts: AbilityContextFactory,
) : IAbilityGate {

    override fun contextBuilder(player: Player?, reason: String?) =
        contexts.builder(player, reason)

    override fun contextForPlayer(player: Player?, reason: String?) =
        contexts.forPlayer(player, reason)

    override fun contextForGame(reason: String?) =
        contexts.forGame(reason)

    override fun config(abilityId: AbilityId) =
        abilities.config(abilityId)

    override fun isEnabled(abilityId: AbilityId?, context: AbilityContext?) =
        abilities.isEnabled(abilityId, context)

}
