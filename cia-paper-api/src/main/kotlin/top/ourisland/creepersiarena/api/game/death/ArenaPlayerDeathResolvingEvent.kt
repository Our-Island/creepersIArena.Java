package top.ourisland.creepersiarena.api.game.death

import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

class ArenaPlayerDeathResolvingEvent(
    @get:JvmName("victim") val victim: Player,
    @get:JvmName("killer") val killer: Player?,
    @get:JvmName("result") val result: DeathResult
) : Event() {

    override fun getHandlers() =
        handlerList

    companion object {

        @JvmStatic
        val handlerList = HandlerList()

    }

}
