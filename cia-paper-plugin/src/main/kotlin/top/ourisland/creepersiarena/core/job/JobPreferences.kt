package top.ourisland.creepersiarena.core.job

import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.paper.api.CiaIdPdcCodec

class JobPreferences(
    plugin: Plugin,
    private val jobs: JobManager,
    private val log: Logger
) {

    private val key = NamespacedKey(plugin, "selected_job")

    fun load(player: Player): JobId? {
        val saved = CiaIdPdcCodec.read(
            player.persistentDataContainer,
            key,
            JobId::of
        )
        if (saved != null && jobs.getJob(saved) != null)
            return saved

        val first = jobs.allJobIds.firstOrNull()
        if (first == null)
            log.warn("[Lobby] No available job to select for {}", player.name)
        else
            save(player, first)
        return first
    }

    fun save(player: Player, job: JobId) =
        CiaIdPdcCodec.write(player.persistentDataContainer, key, job)

}
