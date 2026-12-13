package top.ourisland.creepersiarena.defaultcontent

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.game.player.PlayerSession
import top.ourisland.creepersiarena.paper.api.JobLookup
import top.ourisland.creepersiarena.paper.api.PlayerSkills
import top.ourisland.creepersiarena.paper.api.SkillHotbar
import java.util.function.LongSupplier

class DefaultLoadoutService(
    private val jobs: JobLookup,
    private val skills: PlayerSkills,
    private val hotbar: SkillHotbar,
    private val nowTick: LongSupplier,
) {

    fun apply(player: Player?, session: PlayerSession?) {
        if (player == null || session == null) return
        val inventory = player.inventory
        inventory.clear()
        inventory.armorContents = arrayOfNulls(4)
        inventory.setItemInOffHand(null)

        val job = jobs.getJob(session.selectedJob() ?: return) ?: return
        val items = job.hotbarTemplate(session)
        if (items != null && items.size >= 9) {
            (0..8).forEach { inventory.setItem(it, items[it]?.clone()) }
        }
        val armor = job.armorTemplate(session)
        if (armor != null && armor.size == 4) {
            inventory.armorContents = Array(4) { armor[it]?.clone() }
        }
        hotbar.render(player, skills.skillsOf(player), nowTick.asLong)
    }

}
