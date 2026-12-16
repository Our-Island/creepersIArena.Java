package top.ourisland.creepersiarena.core.game.lobby.item

import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.config.LangKeyResolver
import top.ourisland.creepersiarena.core.config.Translations
import top.ourisland.creepersiarena.core.job.JobManager

class LobbyItemFactory(
    private val codec: LobbyItemCodec,
    private val jobs: JobManager,
    private val translations: Translations,
) {

    @Suppress("UsePropertyAccessSyntax")
    fun jobSelectButton(jobId: JobId, selectedJob: JobId?): ItemStack? {
        val selected = jobId == selectedJob
        val job = jobs.getJob(jobId) ?: return null
        val item = job.display().clone()
        item.amount = 1
        val meta = item.itemMeta
        if (meta != null) {
            val baseName = resolveJobName(meta, jobId, jobId.asString())
            meta.displayName(
                if (selected)
                    Component.text("[选择中] ").append(baseName) else baseName,
            )
            meta.setEnchantmentGlintOverride(selected)
            item.setItemMeta(meta)
        }
        codec.markJobId(item, jobId)
        return item
    }

    private fun resolveJobName(meta: ItemMeta, jid: JobId, fallback: String): Component {
        val key = LangKeyResolver.jobName(jid)
        translations[key]?.let { return Component.text(it) }
        val itemName = meta.displayName()
        return itemName ?: Component.text(fallback)
    }

    fun jobPageNextButton(nextPage: Int): ItemStack {
        val item = ItemStack(Material.OAK_HANGING_SIGN)
        val meta = item.itemMeta
        meta.displayName(Component.text("下一页"))
        meta.lore(listOf(Component.text("右键翻到第 $nextPage 页")))
        item.itemMeta = meta
        codec.markAction(item, LobbyAction.JOB_PAGE_NEXT)
        codec.markJobPage(item, nextPage)
        return item
    }

    fun teamCycleButton(team: TeamId?, selectableTeams: List<TeamId>): ItemStack {
        val item = ItemStack(teamMaterial(team, selectableTeams))
        val meta = item.itemMeta
        val label = team?.value ?: "随机分队"
        meta.displayName(Component.text("切换队伍"))
        meta.lore(
            listOf(
                Component.text("当前: $label"),
                Component.text("可选: ${selectableTeams.size}"),
                Component.text("右键切换"),
            ),
        )
        item.itemMeta = meta
        codec.markAction(item, LobbyAction.TEAM_CYCLE)
        return item
    }

    private fun teamMaterial(team: TeamId?, selectableTeams: List<TeamId>): Material =
        when (team) {
            null -> Material.WHITE_WOOL
            else -> when (team.value) {
                "red" -> Material.RED_WOOL
                "blue" -> Material.LIGHT_BLUE_WOOL
                "green" -> Material.LIME_WOOL
                "yellow" -> Material.YELLOW_WOOL
                "aqua", "cyan" -> Material.CYAN_WOOL
                "purple" -> Material.PURPLE_WOOL
                "white" -> Material.WHITE_WOOL
                "black" -> Material.BLACK_WOOL
                else -> {
                    val index = selectableTeams.indexOf(team)
                    val colors = listOf(
                        Material.RED_WOOL,
                        Material.LIGHT_BLUE_WOOL,
                        Material.LIME_WOOL,
                        Material.YELLOW_WOOL,
                        Material.CYAN_WOOL,
                        Material.PURPLE_WOOL,
                        Material.WHITE_WOOL,
                        Material.BLACK_WOOL
                    )
                    if (index < 0)
                        Material.WHITE_WOOL
                    else
                        colors[index % colors.size]
                }
            }
        }

    fun backToHubButton(): ItemStack {
        val item = ItemStack(Material.CAMPFIRE)
        val meta = item.itemMeta
        meta.displayName(Component.text("返回大厅"))
        meta.lore(listOf(Component.text("右键返回大厅")))
        item.itemMeta = meta
        codec.markAction(item, LobbyAction.BACK_TO_HUB)
        return item
    }

}
