package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor.*
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.defaultcontent.DefaultLoadoutService
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.Stage
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealState
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import top.ourisland.creepersiarena.paper.api.LobbyKits
import top.ourisland.creepersiarena.paper.api.Msg

internal class StealLoadout(
    private val kit: DefaultLoadoutService,
    private val lobby: LobbyKits,
    private val cooldownSeconds: Int,
) {

    fun enter(
        player: Player,
        selection: LobbySelection,
        state: StealState
    ) {
        player.gameMode = GameMode.ADVENTURE
        when (state.stage) {
            is Stage.Selection -> {
                lobby.applyJobSelectionKit(player, selection)
                Msg.actionBar(player, text("请选择本轮职业", AQUA))
            }

            is Stage.Playing -> {
                kit.apply(player, selection)
                val team = state.players.teams[player.uniqueId]
                if (team == StealTeam.BLUE) player.inventory.setItem(6, bluePickaxe())
                val message = when (team) {
                    null -> text("进入偷窃回合", GREEN)
                    else -> text("你是", WHITE).append(text(team.displayNameZh, team.color))
                }
                Msg.actionBar(player, message)
            }

            else -> {
                player.inventory.clear()
                player.inventory.armorContents = arrayOfNulls(4)
                player.inventory.setItemInOffHand(null)
                Msg.actionBar(player, text("等待偷窃模式阶段切换", GRAY))
            }
        }
    }

    private fun bluePickaxe() =
        ItemStack(Material.IRON_PICKAXE).apply {
            editMeta {
                it.displayName(text("铁镐", WHITE))
                it.lore(
                    listOf(
                        text("✎ 用于拆除红石矿", GRAY),
                        text("❃ 左键使用", GRAY),
                        text("❃ $cooldownSeconds 秒冷却", GRAY),
                    )
                )
                it.isUnbreakable = true
                it.addItemFlags(
                    ItemFlag.HIDE_ATTRIBUTES,
                    ItemFlag.HIDE_UNBREAKABLE
                )
            }
        }

}
