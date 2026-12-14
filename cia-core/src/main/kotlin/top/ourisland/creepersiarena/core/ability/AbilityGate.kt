package top.ourisland.creepersiarena.core.ability

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.AbilityContext
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import java.util.function.Supplier

class AbilityContextFactory(private val players: Supplier<SessionRoster?>) {

    fun builder(player: Player?, reason: String?): AbilityContext.Builder {
        val session = players.get()?.active()
        val view = session?.snapshot() as? RosterSnapshot<*>
        return AbilityContext.builder()
                .modeId(session?.context?.mode)
                .arenaId(session?.context?.arena)
                .phase(view?.phaseName)
                .player(player)
                .reason(reason)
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
