package top.ourisland.creepersiarena.paper.adapter

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.paper.api.RegionTarget
import top.ourisland.creepersiarena.paper.api.Task
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.*
import java.util.concurrent.CompletableFuture
import kotlin.math.floor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.await

data class Position(
    val world: UUID,
    val x: Double,
    val y: Double,
    val z: Double,
    val yaw: Float,
    val pitch: Float,
) {

    val region: RegionTarget
        get() = RegionTarget(
            world,
            floor(x).toInt() shr 4,
            floor(z).toInt() shr 4
        )

    fun resolve() =
        Location(
            checkNotNull(Bukkit.getWorld(world)),
            x, y, z,
            yaw, pitch
        )

}

data class EntitySnapshot(
    val id: UUID,
    val position: Position,
    val valid: Boolean
)

data class PlayerSnapshot(
    val entity: EntitySnapshot,
    val name: String,
    val online: Boolean
)

data class WorldSnapshot(
    val id: UUID,
    val name: String,
    val minHeight: Int,
    val maxHeight: Int
)

fun Entity.snapshot(): EntitySnapshot {
    check(Bukkit.isOwnedByCurrentRegion(this))
    val point = location
    val position = Position(
        world.uid,
        point.x, point.y, point.z,
        point.yaw, point.pitch
    )

    return EntitySnapshot(uniqueId, position, isValid)
}

fun Player.playerSnapshot() =
    PlayerSnapshot(snapshot(), name, isOnline)

fun org.bukkit.World.worldSnapshot() =
    WorldSnapshot(uid, name, minHeight, maxHeight)

private suspend fun Task.finish(): TaskResult =
    use {
        completion().await()
    }

class PaperEffects(private val scheduler: PaperScheduler) {

    suspend fun entity(id: UUID, action: (Entity) -> Unit): TaskResult =
        scheduler.withEntity(id, 0) {
            check(Bukkit.isOwnedByCurrentRegion(it))
            action(it)
        }.finish()

    suspend fun player(id: UUID, action: (Player) -> Unit): TaskResult =
        entity(id) { action(it as Player) }

    suspend fun message(id: UUID, text: Component) =
        player(id) { it.sendMessage(text) }

    suspend fun inventory(id: UUID, slot: Int, material: Material, amount: Int) =
        player(id) {
            it.inventory.setItem(
                slot,
                ItemStack.of(material, amount)
            )
        }

    suspend fun world(position: Position, action: (Location) -> Unit): TaskResult =
        scheduler.region(position.region, 0) {
            val location = position.resolve()
            check(Bukkit.isOwnedByCurrentRegion(location))
            action(location)
        }.finish()

    suspend fun block(position: Position, material: Material) =
        world(position) { it.block.setType(material, false) }

    suspend fun teleport(id: UUID, destination: Position): TaskResult {
        lateinit var transfer: CompletableFuture<Boolean>
        val status = entity(id) {
            transfer = it.teleportAsync(destination.resolve())
        }

        return when {
            status != TaskResult.COMPLETED -> status
            transfer.await() -> TaskResult.COMPLETED
            else -> TaskResult.REJECTED
        }
    }

    suspend fun <T> fanOut(targets: Collection<T>, apply: suspend (T) -> TaskResult) =
        coroutineScope {
            targets.map { target -> async { apply(target) } }.awaitAll()
        }

}
