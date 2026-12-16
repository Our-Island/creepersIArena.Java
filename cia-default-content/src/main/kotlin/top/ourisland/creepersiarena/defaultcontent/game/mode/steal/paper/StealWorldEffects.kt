package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import org.bukkit.*
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealArenaConfig.BlockCuboid
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.RegionTarget
import top.ourisland.creepersiarena.paper.api.Task
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

internal class StealWorldEffects(private val tasks: PaperTasks) : AutoCloseable {

    private val pending = ConcurrentHashMap.newKeySet<Task>()
    private var outstanding = 0
    private var failure: Throwable? = null
    private var waiter: CompletableFuture<Void>? = null

    @Volatile
    private var closed = false

    fun fireworks(players: List<Player>) {
        val candidates = players.map(::adventurer)
        val launches = CompletableFuture
                .allOf(*candidates.toTypedArray())
                .thenRun {
                    candidates.asSequence()
                            .mapNotNull { it.getNow(null) }
                            .take(3)
                            .forEach { player(it, Player::firework) }
                }
        observe(launches)
    }

    fun visit(player: Player, location: Location) {
        observe(
            player
                    .teleportAsync(location)
                    .thenAccept { check(it) { "Tour transfer failed" } }
        )
    }

    private fun observe(stage: CompletableFuture<*>) {
        synchronized(this) { outstanding++ }
        stage.whenComplete { _, error ->
            val completion = synchronized(this) {
                if (error != null && failure == null) failure = error
                outstanding--
                if (outstanding != 0) return@whenComplete
                val waiting = waiter ?: return@whenComplete
                waiter = null
                waiting to takeFailure()
            }
            val (waiting, cause) = completion
            when (cause) {
                null -> waiting.complete(null)
                else -> waiting.completeExceptionally(cause)
            }
        }
    }

    private fun takeFailure() =
        failure.also { failure = null }

    @Synchronized
    fun settled(): CompletableFuture<Void> {
        if (outstanding > 0)
            return waiter
                ?: CompletableFuture<Void>().also { waiter = it }
        val cause = takeFailure()
            ?: return CompletableFuture.completedFuture(null)
        return CompletableFuture.failedFuture(cause)
    }

    private fun adventurer(player: Player): CompletableFuture<Player?> {
        fun eligible(current: Player) =
            current.takeIf { it.isOnline && it.gameMode == GameMode.ADVENTURE }

        if (Bukkit.isOwnedByCurrentRegion(player))
            return CompletableFuture.completedFuture(eligible(player))

        val result = CompletableFuture<Player?>()
        val task = tasks.later(
            player,
            { current, _ -> result.complete(eligible(current)) },
            null,
            1
        )
        track(task)
        task.completion().whenComplete { _, _ -> result.complete(null) }
        return result
    }

    fun player(player: Player, action: (Player) -> Unit) {
        if (closed)
            return
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            action(player)
        } else {
            track(
                tasks.later(
                    player,
                    { current, _ -> action(current) },
                    null,
                    1
                )
            )
        }
    }

    fun fill(cuboids: List<BlockCuboid>, material: Material) {
        for (cuboid in cuboids) {
            val world = cuboid.from.world ?: continue
            val xs = cuboid.xs
            val ys = cuboid.ys
            val zs = cuboid.zs
            for (cx in (xs.first shr 4)..(xs.last shr 4)) {
                for (cz in (zs.first shr 4)..(zs.last shr 4)) {
                    val target = RegionTarget(world.uid, cx, cz)
                    val chunkX = xs.inChunk(cx)
                    val chunkZ = zs.inChunk(cz)
                    if (Bukkit.isOwnedByCurrentRegion(world, cx, cz)) {
                        world.fill(target, chunkX, ys, chunkZ, material)
                    } else {
                        track(tasks.region(target, 1) {
                            Bukkit.getWorld(target.world)
                                    ?.fill(target, chunkX, ys, chunkZ, material)
                        })
                    }
                }
            }
        }
    }

    private fun IntRange.inChunk(chunk: Int): IntRange {
        val origin = chunk shl 4
        return maxOf(first, origin)..minOf(last, origin + 15)
    }

    private fun World.fill(
        target: RegionTarget,
        xs: IntRange,
        ys: IntRange,
        zs: IntRange,
        material: Material,
    ) {
        val chunk = getChunkAt(target.chunkX, target.chunkZ)
        for (x in xs) {
            for (z in zs) {
                for (y in ys)
                    chunk.getBlock(x and 15, y, z and 15)
                            .setType(material, false)
            }
        }
    }

    private fun track(task: Task) {
        pending.add(task)
        if (closed) task.close()
        val stage = task
                .completion()
                .whenComplete { _, _ -> pending.remove(task) }
        observe(
            stage
                    .thenAccept {
                        check(it == TaskResult.COMPLETED || it == TaskResult.RETIRED) {
                            "Steal effect ended with $it"
                        }
                    }
                    .toCompletableFuture()
        )
    }

    override fun close() {
        closed = true
        pending.forEach(Task::close)
    }

}
