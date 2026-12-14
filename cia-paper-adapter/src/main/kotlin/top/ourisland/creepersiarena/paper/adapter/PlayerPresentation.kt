package top.ourisland.creepersiarena.paper.adapter

import net.kyori.adventure.text.Component
import org.bukkit.GameMode
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.game.api.EffectId
import top.ourisland.creepersiarena.game.api.GameCommand
import top.ourisland.creepersiarena.game.api.GameEffect
import top.ourisland.creepersiarena.game.api.player.Member
import top.ourisland.creepersiarena.game.runtime.GameEffectDispatcher
import top.ourisland.creepersiarena.game.runtime.RunningSession
import top.ourisland.creepersiarena.game.runtime.player.*
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.future.await

interface PlayerView {

    fun refresh(player: Player, member: Member, roster: RosterSnapshot<*>, kit: Kit)

    fun enter(player: Player, member: Member, roster: RosterSnapshot<*>)

    fun saveJob(player: Player, job: Presentation.SaveJob)

    fun insideEntrance(player: Player): Boolean

    fun alreadyInHub(player: Player)

}

class PlayerPresentation(
    private val scheduler: PaperScheduler,
    private val connections: PlayerLifecycleManager,
    private val active: () -> RunningSession?,
    private val view: PlayerView,
    private val other: GameEffectDispatcher
) : GameEffectDispatcher {

    override suspend fun dispatch(
        id: EffectId,
        effect: GameEffect
    ): GameCommand? =
        when (effect) {
            !is PlayerEffect -> other.dispatch(id, effect)
            else -> when (val action = effect.presentation) {
                Presentation.AwaitRespawn -> awaitRespawn(effect)
                else -> dispatchOnEntity(id, effect, action)
            }
        }

    private suspend fun dispatchOnEntity(
        id: EffectId,
        effect: PlayerEffect,
        action: Presentation
    ): PlayerInput? {
        val delay = when (action) {
            is Presentation.CheckEntrance -> action.ticks
            else -> 1L
        }
        var transfer: CompletableFuture<Boolean>? = null
        var followUp: PlayerInput? = null

        val task = scheduler.withEntity(
            effect.connection.player.value,
            delay
        ) { entity ->
            val player = entity as? Player ?: return@withEntity
            if (!player.isOnline || !connections.current(effect.connection)) return@withEntity

            val snapshot = active()?.snapshot() as? RosterSnapshot<*> ?: return@withEntity
            if (!effect.appliesTo(snapshot)) return@withEntity
            val member = snapshot.members[effect.connection.player] ?: return@withEntity

            when (action) {
                Presentation.Adventure ->
                    player.gameMode = GameMode.ADVENTURE

                Presentation.Spectator -> {
                    player.gameMode = GameMode.SPECTATOR
                    player.sendActionBar(Component.text("你现在是旁观者"))
                }

                is Presentation.Transfer -> {
                    val position = with(action.point) {
                        Position(world, x, y, z, yaw, pitch)
                    }
                    transfer = player.teleportAsync(position.resolve())
                }

                Presentation.EnterGame ->
                    view.enter(player, member, snapshot)

                is Presentation.Refresh ->
                    view.refresh(player, member, snapshot, action.kit)

                is Presentation.SaveJob ->
                    view.saveJob(player, action)

                Presentation.AlreadyInHub ->
                    view.alreadyInHub(player)

                is Presentation.LeaveCountdown ->
                    player.sendActionBar(Component.text("返回大厅: ${action.deadline.seconds}s"))

                Presentation.NextTick ->
                    followUp = PlayerInput(
                        member,
                        PlayerAction.CompleteRespawn
                    )

                is Presentation.CheckEntrance ->
                    followUp = PlayerInput(
                        member,
                        PlayerAction.CheckZone(
                            action.token,
                            view.insideEntrance(player)
                        )
                    )

                Presentation.AwaitRespawn -> Unit
            }
        }

        when (task.use { it.completion().await() }) {
            TaskResult.COMPLETED ->
                check(transfer?.await() != false) { "Player transfer failed" }

            TaskResult.RETIRED,
            TaskResult.CANCELLED ->
                return null

            TaskResult.REJECTED ->
                error("Player owner rejected $id")
        }
        return followUp
    }

    private suspend fun awaitRespawn(effect: PlayerEffect): PlayerInput? {
        // Folia 26.3 can complete a client respawn without firing PlayerRespawnEvent.
        val ready = CompletableDeferred<PlayerInput?>()
        val task = scheduler.observePlayer(effect.connection.player.value) {
            if (ready.isCompleted) return@observePlayer
            val snapshot = active()?.snapshot() as? RosterSnapshot<*>
            when {
                snapshot == null
                        || !connections.current(effect.connection)
                        || !effect.appliesTo(snapshot) ->
                    ready.complete(null)

                !it.isDead && it.health > 0.0 ->
                    ready.complete(
                        PlayerInput(
                            effect.connection,
                            effect.operation,
                            PlayerAction.ObservedRespawn
                        )
                    )
            }
        }

        task.completion()
                .whenComplete { status, error ->
                    when {
                        error != null ->
                            ready.completeExceptionally(error)

                        status == TaskResult.REJECTED ->
                            ready.completeExceptionally(IllegalStateException("Respawn observer rejected"))

                        else -> ready.complete(null)
                    }
                }
        return task.use { ready.await() }
    }
}
