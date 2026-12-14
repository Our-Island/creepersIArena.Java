package top.ourisland.creepersiarena.api.game.rest

import org.bukkit.entity.Player

interface IRestStateService {

    fun breakRest(
        player: Player?,
        reason: String?
    )

    fun clearRest(player: Player?)

    fun clearAllRest()

}
