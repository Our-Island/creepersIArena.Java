package top.ourisland.creepersiarena.core.game.lobby.item

import org.bukkit.entity.Player
import org.bukkit.inventory.PlayerInventory
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.config.model.GlobalConfig.JobSelectMode
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.paper.api.LobbyKits

class LobbyItemService(
    private val items: LobbyItemFactory,
    private val jobs: JobManager,
    private val config: ConfigManager,
) : LobbyKits {

    override fun applyHubKit(
        player: Player,
        selection: LobbySelection,
        teams: List<TeamId>,
        showJobs: Boolean,
    ) {
        val inventory = player.prepareKit(selection, showJobs)
        val button = when {
            teams.isEmpty() -> null
            else -> items.teamCycleButton(selection.team, teams)
        }
        inventory.setItem(8, button)
    }

    fun applyDeathKit(
        player: Player,
        selection: LobbySelection,
        showJobs: Boolean
    ) {
        player.prepareKit(selection, showJobs)
                .setItem(8, items.backToHubButton())
    }

    override fun applyJobSelectionKit(player: Player, selection: LobbySelection) {
        player.prepareKit(selection, showJobs = true)
    }

    private fun Player.prepareKit(selection: LobbySelection, showJobs: Boolean) =
        inventory.apply {
            clear()
            armorContents = arrayOfNulls(4)
            setItemInOffHand(null)
            if (showJobs) fillJobs(selection)
        }

    private fun PlayerInventory.fillJobs(selection: LobbySelection) {
        val ui = config.globalConfig.ui.lobby
        val ids = jobs.allJobIds
        when (ui.jobSelectMode) {
            JobSelectMode.HOTBAR -> {
                setItem(0, null)
                setItem(7, null)
                val page = selection.page.coerceAtLeast(0)
                val size = ui.jobsPerPage.coerceAtLeast(1)
                val start = page * size
                var slot = 1
                (start until minOf(ids.size, start + size))
                        .forEach {
                            setItem(
                                slot++,
                                items.jobSelectButton(ids[it], selection.job)
                            )
                        }
                while (slot <= 5)
                    setItem(slot++, null)
                setItem(6, items.jobPageNextButton(page + 1))
            }

            JobSelectMode.INVENTORY -> {
                (9..35).forEach { setItem(it, null) }
                ids.take(27).forEachIndexed { index, id ->
                    setItem(9 + index, items.jobSelectButton(id, selection.job))
                }
                setItem(6, items.jobPageNextButton(1))
            }
        }
    }

    fun totalJobs() =
        jobs.allJobIds.size

    fun hasJobId(jobId: JobId?) =
        jobs.getJob(jobId) != null

}
