package top.ourisland.creepersiarena.defaultcontent

import net.kyori.adventure.text.Component
import org.bukkit.GameMode
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.paper.api.*
import java.util.function.LongSupplier

class DefaultLoadoutService(
    private val jobs: JobLookup,
    private val skills: JobSkills,
    private val hotbar: SkillHotbar,
    private val nowTick: LongSupplier,
) {

    fun enterBattle(player: Player, selection: LobbySelection) {
        player.gameMode = GameMode.ADVENTURE
        AttributeUtils.setBaseValue(player, 20.0, Attribute.MAX_HEALTH)
        player.health = (AttributeUtils.baseValue(player, Attribute.MAX_HEALTH) ?: 20.0)
                .coerceAtLeast(1.0)
        apply(player, selection)
        Msg.actionBar(player, Component.text("进入 battle 战场"))
    }

    fun apply(player: Player, selection: LobbySelection) {
        val inventory = player.inventory
        inventory.clear()
        inventory.armorContents = arrayOfNulls(4)
        inventory.setItemInOffHand(null)

        val id = selection.job ?: return
        val job = jobs.getJob(id) ?: return
        val items = job.hotbarTemplate(selection.team)
        if (items != null && items.size >= 9) {
            (0..8).forEach { inventory.setItem(it, items[it]?.clone()) }
        }
        val armor = job.armorTemplate(selection.team)
        if (armor != null && armor.size == 4) {
            inventory.armorContents = Array(4) { armor[it]?.clone() }
        }
        hotbar.render(player, skills.skillsOf(id), nowTick.asLong)
    }

}
