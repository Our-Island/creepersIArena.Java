package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.arguments.LongArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.model.EconomyOperation
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.PlayerSuggestions
import top.ourisland.creepersiarena.core.command.suggestion.RegistrySuggestions

/**
 * Builds the /ciaa economy subtree.
 */
internal class EconomyAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_ECONOMY)
                }
                .executes {
                    commands.current().admin.economy.economyHelp(CiaArguments.sender(it))
                    1
                }
                .then(
                    Commands.literal("balance")
                            .then(
                                CiaArguments.word("player")
                                        .suggests { _, builder ->
                                            PlayerSuggestions.onlinePlayers(builder)
                                        }
                                        .executes {
                                            commands.current().admin.economy.economyBalance(
                                                CiaArguments.sender(it),
                                                StringArgumentType.getString(it, "player"),
                                            )
                                            1
                                        },
                            ),
                )
                .then(amountAction("give", EconomyOperation.GIVE))
                .then(amountAction("take", EconomyOperation.TAKE))
                .then(amountAction("set", EconomyOperation.SET))

    private fun amountAction(
        literal: String,
        operation: EconomyOperation,
    ): LiteralArgumentBuilder<CommandSourceStack> {
        return Commands.literal(literal)
                .then(
                    CiaArguments.word("player")
                            .suggests { _, builder ->
                                PlayerSuggestions.onlinePlayers(builder)
                            }
                            .then(
                                CiaArguments.ciaKey("currency")
                                        .suggests { _, builder ->
                                            RegistrySuggestions.currencyIds(
                                                commands.current().currencies,
                                                builder
                                            )
                                        }
                                        .then(
                                            RequiredArgumentBuilder.argument<CommandSourceStack, Long>(
                                                "amount",
                                                LongArgumentType.longArg(0L),
                                            ).executes {
                                                commands.current().admin.economy.economyAmount(
                                                    CiaArguments.sender(it),
                                                    operation,
                                                    StringArgumentType.getString(it, "player"),
                                                    CiaArguments.currencyId(it, "currency"),
                                                    LongArgumentType.getLong(it, "amount"),
                                                )
                                                1
                                            },
                                        ),
                            ),
                )
    }

}
