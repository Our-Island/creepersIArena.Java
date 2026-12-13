package top.ourisland.creepersiarena.core.game.flow

import org.bukkit.Location
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyAction
import java.util.function.Consumer

sealed interface LeavePlan {
    data object NotPlayer : LeavePlan
    data object NotInSession : LeavePlan
    data object AlreadyInHub : LeavePlan
    data object Immediate : LeavePlan
    data class Scheduled(val seconds: Int) : LeavePlan
}

sealed interface JoinFromHubPlan {
    data object NotPlayer : JoinFromHubPlan
    data object NoActiveGame : JoinFromHubPlan
    data object Joined : JoinFromHubPlan
    data class NotInHub(val state: PlayerState) : JoinFromHubPlan
}

interface PlayerActions {

    fun onPlayerJoinServer(player: Player)

    fun onPlayerLeaveServer(player: Player, reason: LeaveReason)

    fun onPlayerRespawnEvent(player: Player, setLocation: Consumer<Location>)

    fun allowsHubEntrance(player: Player): Boolean

    fun requestJoinFromHubEntrance(player: Player)

    fun requestJoinFromHub(player: Player?): JoinFromHubPlan

    fun requestLeaveToHub(player: Player?, reason: LeaveReason): LeavePlan

    fun acceptsLobbyUiInput(player: Player): Boolean

    fun onLobbyAction(
        player: Player,
        action: LobbyAction,
        page: Int?,
        job: JobId?
    )

    fun onLobbySelectJob(player: Player, job: JobId)

    fun lobbySelectJob(player: Player, job: JobId): Boolean

    fun lobbySelectTeam(player: Player, team: TeamId?): Boolean

    fun refreshLobbyKit(player: Player): Boolean

}
