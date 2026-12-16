package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.PlayerSuggestions
import top.ourisland.creepersiarena.core.command.suggestion.RegistrySuggestions

/**
 * Builds the /ciaa store subtree.
 */
internal class StoreAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_STORE)
                }
                .executes {
                    commands.current().admin.store.storeList(CiaArguments.sender(it))
                    1
                }
                .then(
                    Commands.literal("list")
                            .executes {
                                commands.current().admin.store.storeList(CiaArguments.sender(it))
                                1
                            },
                )
                .then(
                    Commands.literal("open")
                            .then(
                                CiaArguments.word("player")
                                        .suggests { _, builder ->
                                            PlayerSuggestions.onlinePlayers(builder)
                                        }
                                        .then(
                                            CiaArguments.ciaKey("store_id")
                                                    .suggests { _, builder ->
                                                        RegistrySuggestions.storeIds(
                                                            commands.current().stores,
                                                            builder
                                                        )
                                                    }
                                                    .executes {
                                                        commands.current().admin.store.openStore(
                                                            CiaArguments.sender(it),
                                                            StringArgumentType.getString(
                                                                it,
                                                                "player"
                                                            ),
                                                            CiaArguments.storeId(it, "store_id"),
                                                        )
                                                        1
                                                    },
                                        ),
                            ),
                )

}
