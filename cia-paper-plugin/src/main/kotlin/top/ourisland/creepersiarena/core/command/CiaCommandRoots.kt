package top.ourisland.creepersiarena.core.command

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import top.ourisland.creepersiarena.core.command.tree.AdminCommandTree
import top.ourisland.creepersiarena.core.command.tree.PlayerCommandTree

/**
 * Owns the shared handler instances used to build player and admin command roots.
 */
internal class CiaCommandRoots(commands: CommandAccess) {

    private val playerTree = PlayerCommandTree(commands)
    private val adminTree = AdminCommandTree(commands)

    fun playerRoot(): LiteralArgumentBuilder<CommandSourceStack> =
        playerTree.build(PLAYER_ROOT_LITERAL)

    fun adminRoot(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        adminTree.build(literal)

}
