package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.RegistrySuggestions

/**
 * Builds the /ciaa extension subtree.
 */
internal class ExtensionAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_EXTENSION)
                }
                .executes {
                    commands.current().admin.extension.extensionsList(CiaArguments.sender(it))
                    1
                }
                .then(
                    Commands.literal("list")
                            .executes {
                                commands.current().admin.extension.extensionsList(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .then(
                    Commands.literal("info")
                            .then(
                                CiaArguments.word("extension_id")
                                        .suggests { _, builder ->
                                            RegistrySuggestions.extensionIds(
                                                commands.current().extensions,
                                                builder
                                            )
                                        }
                                        .executes {
                                            commands.current().admin.extension.extensionInfo(
                                                CiaArguments.sender(it),
                                                StringArgumentType.getString(it, "extension_id"),
                                            )
                                            1
                                        },
                            )
                            .executes {
                                commands.current().admin.extension.extensionInfo(
                                    CiaArguments.sender(it),
                                    "",
                                )
                                1
                            },
                )
                .then(
                    Commands.literal("dump")
                            .executes {
                                commands.current().admin.extension.extensionsDump(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )

}
