package top.ourisland.creepersiarena.paper.api

import org.bukkit.entity.Player
import org.bukkit.event.HandlerList
import org.bukkit.event.player.PlayerEvent

/** Fired on the player owner after a client respawn completed without PlayerRespawnEvent. */
class ObservedRespawnEvent(player: Player) : PlayerEvent(player) {

    override fun getHandlers() =
        handlerListInstance

    companion object {

        private val handlerListInstance = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerListInstance

    }

}
