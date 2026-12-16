package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.arguments.BoolArgumentType
import com.mojang.brigadier.arguments.DoubleArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.CiaSuggestions
import top.ourisland.creepersiarena.core.command.suggestion.RegistrySuggestions

private val BOOLEAN_SUGGESTIONS = listOf("true", "false")

/**
 * Builds the grouped /ciaa game subtree.
 */
internal class GameAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_GAME)
                }
                .executes {
                    commands.current().admin.game.gameUsage(CiaArguments.sender(it))
                    1
                }
                .then(mode())
                .then(arena())
                .then(skip())
                .then(cooldown())
                .then(regen())
                .then(mutation())
                .then(entrance())

    private fun mode(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("mode")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_MODE)
                }
                .then(
                    CiaArguments.ciaKey("mode_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.modeIds(
                                    commands.current().playerModes(),
                                    builder
                                )
                            }
                            .executes {
                                commands.current().admin.game.mode(
                                    CiaArguments.sender(it),
                                    CiaArguments.modeId(it, "mode_id"),
                                )
                                1
                            },
                )
                .executes {
                    commands.current().admin.game.modeUsage(CiaArguments.sender(it))
                    1
                }

    private fun arena(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("arena")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_ARENA)
                }
                .then(
                    CiaArguments.word("arena_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.arenaIds(commands.current().arenas, builder)
                            }
                            .executes {
                                try {
                                    commands.current().admin.game.arena(
                                        CiaArguments.sender(it),
                                        CiaArguments.arenaId(it, "arena_id"),
                                    )
                                } catch (exception: IllegalArgumentException) {
                                    commands.current().admin.game.invalidArena(
                                        CiaArguments.sender(it),
                                        exception.message ?: "",
                                    )
                                }
                                1
                            },
                )
                .executes {
                    commands.current().admin.game.arenaUsage(CiaArguments.sender(it))
                    1
                }

    private fun skip(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("skip")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_SKIP)
                }
                .then(
                    CiaArguments.word("arena_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.arenaIds(commands.current().arenas, builder)
                            }
                            .executes {
                                try {
                                    commands.current().admin.game.skip(
                                        CiaArguments.sender(it),
                                        CiaArguments.arenaId(it, "arena_id"),
                                    )
                                } catch (exception: IllegalArgumentException) {
                                    commands.current().admin.game.invalidArena(
                                        CiaArguments.sender(it),
                                        exception.message ?: "",
                                    )
                                }
                                1
                            },
                )
                .executes {
                    commands.current().admin.game.skip(CiaArguments.sender(it), null)
                    1
                }

    private fun cooldown(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("cooldown")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_COOLDOWN)
                }
                .then(
                    RequiredArgumentBuilder.argument<CommandSourceStack, Double>(
                        "factor",
                        DoubleArgumentType.doubleArg(0.0),
                    ).executes {
                        commands.current().admin.controls.setCooldownFactor(
                            CiaArguments.sender(it),
                            DoubleArgumentType.getDouble(it, "factor"),
                        )
                        1
                    },
                )
                .executes {
                    commands.current().admin.controls.cooldownUsage(CiaArguments.sender(it))
                    1
                }

    private fun regen(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("regen")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_REGENERATION)
                }
                .then(
                    RequiredArgumentBuilder.argument<CommandSourceStack, Double>(
                        "factor",
                        DoubleArgumentType.doubleArg(0.0),
                    ).executes {
                        commands.current().admin.controls.setRegenerationFactor(
                            CiaArguments.sender(it),
                            DoubleArgumentType.getDouble(it, "factor"),
                        )
                        1
                    },
                )
                .executes {
                    commands.current().admin.controls.regenerationStatus(CiaArguments.sender(it))
                    1
                }

    private fun mutation(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("mutation")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_MUTATION)
                }
                .then(
                    Commands.literal("trigger")
                            .executes {
                                commands.current().admin.controls.triggerMutation(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .then(
                    RequiredArgumentBuilder.argument<CommandSourceStack, Boolean>(
                        "enabled",
                        BoolArgumentType.bool(),
                    )
                            .suggests { _, builder ->
                                CiaSuggestions.staticValues(builder, BOOLEAN_SUGGESTIONS)
                            }
                            .executes {
                                commands.current().admin.controls.setMutationEnabled(
                                    CiaArguments.sender(it),
                                    BoolArgumentType.getBool(it, "enabled"),
                                )
                                1
                            },
                )
                .executes {
                    commands.current().admin.controls.mutationStatus(CiaArguments.sender(it))
                    1
                }

    private fun entrance(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("entrance")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_ENTRANCE)
                }
                .then(
                    RequiredArgumentBuilder.argument<CommandSourceStack, Boolean>(
                        "enabled",
                        BoolArgumentType.bool(),
                    )
                            .suggests { _, builder ->
                                CiaSuggestions.staticValues(builder, BOOLEAN_SUGGESTIONS)
                            }
                            .executes {
                                commands.current().admin.controls.entrance(
                                    CiaArguments.sender(it),
                                    BoolArgumentType.getBool(it, "enabled"),
                                )
                                1
                            },
                )
                .executes {
                    commands.current().admin.controls.entranceUsage(CiaArguments.sender(it))
                    1
                }

}
