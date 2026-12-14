package top.ourisland.creepersiarena.core.command

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.command.handler.AdminHandlers
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.handler.PlayerHandlers
import top.ourisland.creepersiarena.core.command.tree.AdminCommandTree
import top.ourisland.creepersiarena.core.command.tree.PlayerCommandTree

/**
 * Owns the shared handler instances used to build player and admin command roots.
 */
class CiaCommandRoots(runtime: BootstrapRuntime) {

    private val playerTree: PlayerCommandTree
    private val adminTree: AdminCommandTree

    fun playerRoot(): LiteralArgumentBuilder<CommandSourceStack> =
        playerTree.build(CiaCommandConstants.PLAYER_ROOT_LITERAL)

    fun adminRoot(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        adminTree.build(literal)

    init {
        val context = CommandHandlerContext(runtime)
        val playerHandlers = PlayerHandlers(context)
        val adminHandlers = AdminHandlers(context)

        this.adminTree = AdminCommandTree(runtime, adminHandlers)
        this.playerTree = PlayerCommandTree(runtime, playerHandlers)
    }

}
