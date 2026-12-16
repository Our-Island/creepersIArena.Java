package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions

internal class DatabaseAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires { CiaArguments.hasPermission(it, CiaPermissions.ADMIN_DATABASE) }
                .executes { status(it) }
                .then(Commands.literal("status").executes { status(it) })
                .then(Commands.literal("ping").executes {
                    commands.current().admin.database.ping(CiaArguments.sender(it))
                    1
                })
                .then(Commands.literal("tables").executes {
                    commands.current().admin.database.tables(CiaArguments.sender(it))
                    1
                })

    private fun status(context: CommandContext<CommandSourceStack>): Int {
        commands.current().admin.database.status(CiaArguments.sender(context))
        return 1
    }

}
