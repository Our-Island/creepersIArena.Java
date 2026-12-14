package top.ourisland.creepersiarena.core.bootstrap

import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.game.death.DeathResolutionService
import top.ourisland.creepersiarena.core.game.lobby.LobbyService
import top.ourisland.creepersiarena.core.game.lobby.item.LobbyItemService
import top.ourisland.creepersiarena.core.job.JobPreferences
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import top.ourisland.creepersiarena.game.api.EffectId
import top.ourisland.creepersiarena.game.api.GameCommand
import top.ourisland.creepersiarena.game.api.GameEffect
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.player.*
import top.ourisland.creepersiarena.paper.adapter.PaperEffects
import top.ourisland.creepersiarena.paper.adapter.PaperScheduler
import top.ourisland.creepersiarena.paper.adapter.PlayerPresentation
import top.ourisland.creepersiarena.paper.adapter.PlayerView
import top.ourisland.creepersiarena.paper.api.ObservedRespawnEvent
import top.ourisland.creepersiarena.paper.api.PlayerInventoryUpdate
import top.ourisland.creepersiarena.paper.api.PlayerInventoryUpdate.Reason
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.future.await
import top.ourisland.creepersiarena.api.game.death.DeathResult as ResolvedDeath

internal class SessionPlayers(
    private val rt: BootstrapRuntime,
    scheduler: PaperScheduler,
    private val connections: PlayerLifecycleManager,
) : PlayerView {

    private val extensions get() = rt.requireService(ExtensionRuntime::class.java)
    private val effects = PaperEffects(scheduler)
    private val messenger = CommandMessenger()

    val presentation = PlayerPresentation(
        scheduler,
        connections,
        { extensions.sessions.active() },
        this,
        ::resolve,
    )

    suspend fun hub(arrival: HubArrival) {
        val connection = arrival.connection
        var transfer: CompletableFuture<Boolean>? = null
        val status = effects.player(connection.player.value) { player ->
            if (!connections.current(connection) || !player.isOnline) return@player
            val lobby = rt.requireService(LobbyService::class.java)
            player.gameMode = GameMode.ADVENTURE
            transfer = player.teleportAsync(lobby.lobbyAnchor("hub"))
            rt.requireService(LobbyItemService::class.java)
                    .applyHubKit(
                        player,
                        arrival.selection,
                        emptyList(),
                        true
                    )
        }
        check(status == TaskResult.COMPLETED || status == TaskResult.RETIRED) {
            "Hub entry for $connection ended with $status"
        }
        transfer?.handle { success, failure ->
            if (!connections.current(connection)) return@handle
            if (failure != null)
                rt.log.error("Hub teleport failed for {}", connection.player, failure)
            else if (success == false)
                rt.log.warn("Hub teleport declined for {}", connection.player)
        }?.await()
    }

    override fun refresh(
        player: Player,
        member: Member,
        roster: RosterSnapshot<*>,
        kit: Kit
    ) {
        val kits = rt.requireService(LobbyItemService::class.java)
        val reason = when (kit) {
            Kit.READY -> Reason.READY
            Kit.ATTACHED_HUB -> Reason.ATTACHED_HUB
            else -> Reason.REFRESH
        }
        val update = PlayerInventoryUpdate(player, member, roster, reason)
        val selection = update.selection
        when (kit) {
            Kit.HUB, Kit.ATTACHED_HUB ->
                kits.applyHubKit(
                    player,
                    selection,
                    roster.teams(member),
                    roster.showJobs(member)
                )

            Kit.DEATH, Kit.OBSERVED_DEATH -> {
                kits.applyDeathKit(
                    player,
                    selection,
                    roster.showJobs(member)
                )
                if (kit == Kit.OBSERVED_DEATH) ObservedRespawnEvent(player).callEvent()
            }

            Kit.SELECTION -> kits.applyJobSelectionKit(player, selection)
            Kit.READY -> Unit
        }
        extensions.publish(update)
    }

    override fun enter(
        player: Player,
        member: Member,
        roster: RosterSnapshot<*>
    ) {
        player.gameMode = GameMode.ADVENTURE
        extensions.publish(PlayerInventoryUpdate(player, member, roster, Reason.ENTER))
    }

    override fun saveJob(player: Player, job: Presentation.SaveJob) {
        rt.requireService(JobPreferences::class.java).save(player, job.job)
    }

    override fun insideEntrance(player: Player) =
        rt.requireService(LobbyService::class.java)
                .entryZone("hub")
                ?.contains(player.location) == true

    override fun alreadyInHub(player: Player) =
        messenger.warn(player, "You are already in the hub.")

    private suspend fun resolve(
        id: EffectId,
        effect: GameEffect
    ): GameCommand? {
        require(effect is DeathResult)
        val session = extensions.sessions.active() ?: return null
        if (session.context.session != id.session) return null
        val status = effects.player(effect.victim.player.value) { victim ->
            val roster = session.snapshot() as RosterSnapshot<*>
            val participants = roster.players()
            if (participants[effect.victim.player]?.participation != effect.victim) return@player
            val killer = effect.killer
                    ?.takeIf { participants[it.player]?.participation == it }
                    ?.let { Bukkit.getPlayer(it.player.value) }
            val result = ResolvedDeath(
                victim,
                killer,
                effect.cause,
                killer == null,
                killer != null,
                effect.killerStreak,
                effect.endedStreak,
                effect.label,
            )
            val audience = participants.keys.mapTo(mutableSetOf()) { it.value }
            rt.requireService(DeathResolutionService::class.java)
                    .finish(result, session.context.mode, audience)
        }
        check(status == TaskResult.COMPLETED || status == TaskResult.RETIRED) {
            "Death resolution for $id ended with $status"
        }
        return null
    }

}
