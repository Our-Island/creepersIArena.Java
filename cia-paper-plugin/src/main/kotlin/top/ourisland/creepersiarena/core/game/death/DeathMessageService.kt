package top.ourisland.creepersiarena.core.game.death

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.death.DeathResult
import top.ourisland.creepersiarena.paper.api.Msg
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.*
import kotlin.jvm.optionals.getOrNull

class DeathMessageService(
    private val log: Logger,
    private val registry: DeathResolutionRegistry,
    private val tasks: PaperTasks,
    private val abilities: IAbilityGate,
) {

    fun broadcast(audience: Set<UUID>, result: DeathResult) {
        if (!abilities.isEnabled(
                CoreAbilities.DEATH_MESSAGES,
                result.victim,
                "death_message"
            )
        ) return

        val message = buildMessage(result) ?: return
        audience.forEach {
            val player = Bukkit.getPlayer(it) ?: return@forEach
            if (Bukkit.isOwnedByCurrentRegion(player)) {
                if (player.isOnline) Msg.send(player, message)
                return@forEach
            }

            val task = tasks.later(
                player,
                { current, _ ->
                    if (current.isOnline)
                        Msg.send(current, message)
                },
                null,
                1
            )
            task.completion().whenComplete { status, failure ->
                if (failure != null || status == TaskResult.REJECTED)
                    log.error("[Death] Message delivery failed for {}", it, failure)
            }
        }
    }

    private fun buildMessage(result: DeathResult): Component? {
        registry.messageProviders().forEach { registered ->
            try {
                registered.value.buildMessage(result).getOrNull()?.let { return it }
            } catch (failure: Throwable) {
                log.warn("[Death] Message provider failed for {}", registered.owner, failure)
            }
        }
        return null
    }

}
