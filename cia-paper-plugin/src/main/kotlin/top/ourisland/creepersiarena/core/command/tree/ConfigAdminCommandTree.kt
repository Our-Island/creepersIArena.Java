package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.model.ConfigTarget
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.CiaSuggestions
import top.ourisland.creepersiarena.core.command.suggestion.ConfigSuggestions

private val CONFIG_TARGET_SUGGESTIONS = listOf("config", "arena", "skill")

/**
 * Builds /ciaa config get/list/set/reload.
 */
internal class ConfigAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_CONFIG)
                }
                .then(get())
                .then(list())
                .then(set())
                .then(reload())
                .executes {
                    commands.current().admin.config.configUsage(CiaArguments.sender(it))
                    1
                }

    private fun get(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("get")
                .then(
                    target("target")
                            .then(
                                CiaArguments.word("node")
                                        .suggests { ctx, builder ->
                                            ConfigSuggestions.nodes(
                                                commands.current().config,
                                                ctx,
                                                builder
                                            )
                                        }
                                        .executes {
                                            val target = target(it, "target") ?: return@executes 1
                                            commands.current().admin.config.configGet(
                                                CiaArguments.sender(it),
                                                target,
                                                it.getArgument("node", String::class.java),
                                            )
                                            1
                                        },
                            ),
                )
                .executes {
                    commands.current().admin.config.configUsage(CiaArguments.sender(it))
                    1
                }

    private fun list(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("list")
                .then(
                    target("target")
                            .executes {
                                val target = target(it, "target") ?: return@executes 1
                                commands.current().admin.config.configList(
                                    CiaArguments.sender(it),
                                    target
                                )
                                1
                            },
                )
                .executes {
                    commands.current().admin.config.configUsage(CiaArguments.sender(it))
                    1
                }

    private fun set(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("set")
                .then(
                    target("target")
                            .then(
                                CiaArguments.word("node")
                                        .suggests { ctx, builder ->
                                            ConfigSuggestions.nodes(
                                                commands.current().config,
                                                ctx,
                                                builder
                                            )
                                        }
                                        .then(
                                            Commands.literal("--create")
                                                    .then(
                                                        value("value")
                                                                .suggests { ctx, builder ->
                                                                    ConfigSuggestions.values(
                                                                        commands.current().config,
                                                                        ctx,
                                                                        builder
                                                                    )
                                                                }
                                                                .executes {
                                                                    val target =
                                                                        target(it, "target")
                                                                            ?: return@executes 1
                                                                    commands.current().admin.config.configSet(
                                                                        CiaArguments.sender(it),
                                                                        target,
                                                                        it.getArgument(
                                                                            "node",
                                                                            String::class.java
                                                                        ),
                                                                        StringArgumentType.getString(
                                                                            it,
                                                                            "value"
                                                                        ),
                                                                        true,
                                                                    )
                                                                    1
                                                                },
                                                    ),
                                        )
                                        .then(
                                            value("value")
                                                    .suggests { ctx, builder ->
                                                        ConfigSuggestions.values(
                                                            commands.current().config,
                                                            ctx,
                                                            builder
                                                        )
                                                    }
                                                    .executes {
                                                        val target = target(it, "target")
                                                            ?: return@executes 1
                                                        commands.current().admin.config.configSet(
                                                            CiaArguments.sender(it),
                                                            target,
                                                            it.getArgument(
                                                                "node",
                                                                String::class.java
                                                            ),
                                                            StringArgumentType.getString(
                                                                it,
                                                                "value"
                                                            ),
                                                            false,
                                                        )
                                                        1
                                                    },
                                        ),
                            ),
                )
                .executes {
                    commands.current().admin.config.configUsage(CiaArguments.sender(it))
                    1
                }

    private fun reload(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("reload")
                .executes {
                    commands.current().admin.config.configReload(CiaArguments.sender(it))
                    1
                }

    private fun target(name: String): RequiredArgumentBuilder<CommandSourceStack, String> =
        CiaArguments.word(name)
                .suggests { _, builder ->
                    CiaSuggestions.staticValues(builder, CONFIG_TARGET_SUGGESTIONS)
                }

    private fun target(
        ctx: CommandContext<CommandSourceStack>,
        name: String,
    ): ConfigTarget? {
        val target = CiaArguments.configTarget(ctx, name)
        if (target == null) {
            commands.current().admin.config.unknownConfigTarget(
                CiaArguments.sender(ctx),
                ctx.getArgument(name, String::class.java),
            )
        }
        return target
    }

    private fun value(name: String): RequiredArgumentBuilder<CommandSourceStack, String> =
        RequiredArgumentBuilder.argument(name, StringArgumentType.greedyString())

}
