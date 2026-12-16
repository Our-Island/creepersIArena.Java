package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.Bukkit
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityRemoveEvent
import org.bukkit.event.world.EntitiesLoadEvent
import org.bukkit.persistence.PersistentDataType
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.defaultcontent.job.utils.builtinKey
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.lang.ref.WeakReference
import java.util.*
import java.util.concurrent.ConcurrentHashMap

internal object SkillEntities : Listener {

    private const val OWNER_TAG = "cia_skill3_owner:"
    private val logger = LoggerFactory.getLogger(javaClass)
    private val sources = ConcurrentHashMap<UUID, Source>()

    private class Source(
        val owner: UUID,
        entity: Entity
    ) {

        val reference = WeakReference(entity)

    }

    fun clear() =
        sources.clear()

    fun track(entity: Entity, owner: UUID) {
        if (entity !is Player)
            sources[entity.uniqueId] = Source(owner, entity)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onLoad(event: EntitiesLoadEvent) {
        event.entities.forEach { entity ->
            val raw = entity.persistentDataContainer.get(
                builtinKey("death_source_owner"),
                PersistentDataType.STRING,
            ) ?: entity.scoreboardTags
                    .firstOrNull { it.startsWith(OWNER_TAG) }
                    ?.removePrefix(OWNER_TAG)
            ?: return@forEach
            val owner = runCatching { UUID.fromString(raw) }.getOrNull()
                ?: return@forEach
            track(entity, owner)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onRemove(event: EntityRemoveEvent) {
        val entity = event.entity
        sources.computeIfPresent(entity.uniqueId) { _, source ->
            source.takeUnless { it.reference.get() === entity }
        }
    }

    fun cleanup(
        player: Player,
        tasks: PaperTasks,
        remove: (Entity) -> Unit
    ) {
        val owner = player.uniqueId
        val world = player.world.uid
        for ((id, source) in sources) {
            if (source.owner != owner) continue
            val entity = source.reference.get()
            if (entity == null) {
                sources.remove(id, source)
                continue
            }

            fun cleanupOwned(current: Entity) {
                if (sources[id] === source && current.world.uid == world) remove(current)
            }

            if (Bukkit.isOwnedByCurrentRegion(entity)) {
                cleanupOwned(entity)
            } else {
                tasks
                        .later(
                            entity,
                            { current, _ -> cleanupOwned(current) },
                            null,
                            1
                        )
                        .completion()
                        .whenComplete { result, failure ->
                            when {
                                failure != null -> logger.error(
                                    "Skill cleanup failed for {}",
                                    id,
                                    failure
                                )

                                result == TaskResult.REJECTED -> logger.error(
                                    "Cleanup rejected for {}",
                                    id
                                )
                            }
                        }
            }
        }
    }

}
