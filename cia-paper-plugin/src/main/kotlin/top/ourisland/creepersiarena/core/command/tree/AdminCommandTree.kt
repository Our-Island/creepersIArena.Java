package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.CiaSuggestions

private val ADMIN_LANGUAGE_SUGGESTIONS = listOf("en_us", "zh_cn")

/**
 * Builds the /ciaa admin command tree.
 */
internal class AdminCommandTree(
    private val commands: CommandAccess,
) {

    private val gameTree = GameAdminCommandTree(commands)
    private val abilityTree = AbilityAdminCommandTree(commands)
    private val databaseTree = DatabaseAdminCommandTree(commands)
    private val economyTree = EconomyAdminCommandTree(commands)
    private val storeTree = StoreAdminCommandTree(commands)
    private val extensionTree = ExtensionAdminCommandTree(commands)
    private val configTree = ConfigAdminCommandTree(commands)

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> {
        val root = Commands.literal(literal)
                .requires {
                    commands.ready() && CiaArguments.hasPermission(it, CiaPermissions.ADMIN)
                }
                .executes {
                    commands.current().admin.system.help(CiaArguments.sender(it))
                    1
                }

        root.then(help())
        root.then(gameTree.build("game"))
        root.then(abilityTree.build("ability"))
        root.then(databaseTree.build("database"))
        root.then(economyTree.build("economy"))
        root.then(storeTree.build("store"))
        root.then(language())
        root.then(reload())
        root.then(extensionTree.build("extension"))
        root.then(configTree.build("config"))

        return root
    }

    private fun help(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("help")
                .executes {
                    commands.current().admin.system.help(CiaArguments.sender(it))
                    1
                }

    private fun language(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("language")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_LANGUAGE)
                }
                .then(
                    CiaArguments.word("language_id")
                            .suggests { _, builder ->
                                CiaSuggestions.staticValues(
                                    builder,
                                    ADMIN_LANGUAGE_SUGGESTIONS
                                )
                            }
                            .executes {
                                commands.current().admin.system.language(
                                    CiaArguments.sender(it),
                                    it.getArgument("language_id", String::class.java),
                                )
                                1
                            },
                )
                .executes {
                    commands.current().admin.system.languageUsage(CiaArguments.sender(it))
                    1
                }

    private fun reload(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("reload")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_RELOAD)
                }
                .executes {
                    commands.current().admin.system.reload(CiaArguments.sender(it))
                    1
                }

}
