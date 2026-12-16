package top.ourisland.creepersiarena.core.game.lobby

import org.bukkit.Location
import top.ourisland.creepersiarena.api.region.Region2D

class LobbyService(private val lobbyManager: LobbyManager) {

    fun lobbyAnchor(lobbyId: String): Location =
        lobbyManager.anchorOrSpawn(lobbyId)

    fun lobbyRegion(lobbyId: String): Region2D? =
        lobbyManager.region(lobbyId)

    fun entryZone(lobbyId: String): EntryZone? =
        lobbyManager.entryZone(lobbyId)

}
