package top.ourisland.creepersiarena.paper.adapter

import io.papermc.paper.threadedregions.scheduler.EntityScheduler
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityRemoveEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.IllegalPluginAccessException
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.RegionTarget
import top.ourisland.creepersiarena.paper.api.Task
import java.lang.ref.WeakReference
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.function.BiConsumer
import java.util.function.Consumer

class PaperScheduler(private val plugin: Plugin) :
    PaperTasks,
    AutoCloseable,
    Listener {

    private val server = plugin.server
    private val tasks = ConcurrentHashMap.newKeySet<PaperTask>()

    @Volatile
    private var closed = false

    private class Owner(entity: Entity) {

        val reference = WeakReference(entity)
        val scheduler: EntityScheduler = entity.scheduler

    }

    private val owners = ConcurrentHashMap<UUID, Owner>()

    fun bind(entity: Entity): UUID {
        val id = entity.uniqueId
        owners[id] = Owner(entity)
        return id
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onJoin(event: PlayerJoinEvent) {
        bind(event.player)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        unbind(event.player)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onRemove(event: EntityRemoveEvent) {
        unbind(event.entity)
    }

    private fun unbind(entity: Entity) {
        owners.computeIfPresent(entity.uniqueId) { _, owner ->
            owner.takeUnless { it.reference.get() === entity }
        }
    }

    override fun global(delayTicks: Long, action: Runnable): Task =
        schedule(delayTicks) { task ->
            server.globalRegionScheduler.runDelayed(
                plugin,
                { task.run(action) },
                delayTicks.delay
            )
        }

    override fun repeatTicks(
        initial: Long,
        period: Long,
        action: Runnable
    ): Task {
        require(period > 0)

        return schedule(initial, repeating = true) { task ->
            server.globalRegionScheduler.runAtFixedRate(
                plugin,
                { task.run(action) },
                initial.delay,
                period
            )
        }
    }

    override fun async(action: Runnable): Task =
        schedule(0) { task ->
            server.asyncScheduler.runNow(plugin) { task.run(action) }
        }

    override fun region(
        target: RegionTarget,
        delayTicks: Long,
        action: Runnable
    ): Task =
        schedule(delayTicks) { task ->
            val world = server.getWorld(target.world) ?: return@schedule null
            server.regionScheduler.runDelayed(
                plugin,
                world,
                target.chunkX,
                target.chunkZ,
                {
                    if (server.getWorld(target.world) !== world) task.retire()
                    else task.run(action)
                },
                delayTicks.delay
            )
        }

    override fun entity(
        id: UUID,
        delayTicks: Long,
        action: Runnable
    ): Task =
        withEntity(id, delayTicks) { action.run() }

    fun withEntity(
        id: UUID,
        delayTicks: Long,
        action: (Entity) -> Unit
    ): Task {
        require(delayTicks >= 0)
        val owner = owners[id] ?: return PaperTask().apply { retire() }

        return schedule(delayTicks) { task ->
            owner.scheduler.runDelayed(
                plugin,
                {
                    val current = owner.reference.get()
                    if (current == null || owners[id] !== owner) {
                        owners.remove(id, owner)
                        task.retire()
                    } else {
                        task.run { action(current) }
                    }
                },
                {
                    owners.remove(id, owner)
                    task.retire()
                },
                delayTicks.delay
            )
        }
    }

    internal fun observePlayer(id: UUID, action: (Player) -> Unit): Task {
        val owner = owners[id] ?: return PaperTask().apply { retire() }
        return schedule(1, repeating = true) { task ->
            owner.scheduler.runAtFixedRate(
                plugin,
                {
                    val player = owner.reference.get() as? Player
                    when {
                        player == null || owners[id] !== owner -> task.retire()
                        else -> task.run { action(player) }
                    }
                },
                task::retire,
                1L,
                1L
            )
        }
    }

    override fun <E : Entity> later(
        entity: E,
        action: BiConsumer<E, Task>,
        retired: Runnable?,
        delay: Long,
    ): Task =
        onEntity(entity, action, retired, delay, null)

    override fun <E : Entity> repeating(
        entity: E,
        action: BiConsumer<E, Task>,
        retired: Runnable?,
        delay: Long,
        period: Long,
    ): Task {
        require(period > 0)
        return onEntity(entity, action, retired, delay, period)
    }

    private fun <E : Entity> onEntity(
        entity: E,
        action: BiConsumer<E, Task>,
        retired: Runnable?,
        delay: Long,
        period: Long?,
    ): Task {
        val reference = WeakReference(entity)
        val scheduler = entity.scheduler

        return schedule(delay, period != null, retired) { task ->
            val callback = Consumer<ScheduledTask> {
                val current = reference.get()
                if (current == null || current.scheduler !== scheduler) {
                    task.retire()
                } else {
                    task.run { action.accept(current, task) }
                }
            }

            if (period == null) {
                scheduler.runDelayed(
                    plugin,
                    callback,
                    task::retire,
                    delay.delay
                )
            } else {
                scheduler.runAtFixedRate(
                    plugin,
                    callback,
                    task::retire,
                    delay.delay,
                    period
                )
            }
        }
    }

    private inline fun schedule(
        delay: Long,
        repeating: Boolean = false,
        retired: Runnable? = null,
        submit: (PaperTask) -> ScheduledTask?,
    ): Task {
        require(delay >= 0)
        val task = PaperTask(repeating, retired)
        tasks.add(task)
        task.completion().whenComplete { _, error ->
            tasks.remove(task)
            if (error != null) plugin.slF4JLogger.error("Scheduled action failed", error)
        }

        if (closed) {
            task.reject()
            return task
        }

        try {
            val handle = submit(task)
            if (handle == null) task.retire()
            else task.bind { handle.cancel() }
        } catch (_: IllegalPluginAccessException) {
            task.reject()
        } catch (error: RuntimeException) {
            task.fail(error)
        }

        return task
    }

    override fun close() {
        closed = true
        owners.clear()
        tasks.forEach { it.close() }
    }

    private val Long.delay: Long
        get() = coerceAtLeast(1)

}
