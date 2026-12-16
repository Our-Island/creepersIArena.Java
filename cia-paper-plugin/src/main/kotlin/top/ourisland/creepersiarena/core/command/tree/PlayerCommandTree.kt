package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.CiaSuggestions
import top.ourisland.creepersiarena.core.command.suggestion.RegistrySuggestions

private val PLAYER_LANGUAGE_SUGGESTIONS = listOf(
    "default",
    "en_us",
    "zh_cn"
)
private val PREFERENCE_BOOLEAN_SUGGESTIONS = listOf(
    "on", "off",
    "true", "false"
)
private val TEAM_SUGGESTIONS = listOf(
    "random",
    "1", "2", "3", "4",
    "red", "blue", "green", "yellow",
    "aqua", "cyan", "purple", "white", "black"
)

/**
 * Builds the /cia player command subtree.
 */
internal class PlayerCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> {
        val root = Commands.literal(literal)
                .requires { commands.ready() }
                .executes {
                    commands.current().player.help.help(CiaArguments.sender(it))
                    1
                }

        root.then(help())
        root.then(join())
        root.then(leave())
        root.then(job())
        root.then(team())
        root.then(language())
        root.then(pref())
        root.then(balance())
        root.then(store())
        root.then(particles())

        return root
    }

    private fun help(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("help")
                .executes {
                    commands.current().player.help.help(CiaArguments.sender(it))
                    1
                }

    private fun join(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("join")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_JOIN)
                }
                .executes {
                    commands.current().player.game.join(CiaArguments.sender(it))
                    1
                }

    private fun leave(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("leave")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_LEAVE)
                }
                .executes {
                    commands.current().player.game.leave(CiaArguments.sender(it))
                    1
                }

    private fun job(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("job")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_JOB)
                }
                .then(
                    CiaArguments.ciaKey("job_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.jobIds(commands.current().jobs, builder)
                            }
                            .executes {
                                commands.current().player.game.job(
                                    CiaArguments.sender(it),
                                    CiaArguments.jobId(it, "job_id")
                                )
                                1
                            },
                )
                .executes {
                    commands.current().player.game.jobOverview(CiaArguments.sender(it))
                    1
                }

    private fun team(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("team")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_TEAM)
                }
                .then(
                    CiaArguments.word("team")
                            .suggests { _, builder ->
                                CiaSuggestions.staticValues(
                                    builder,
                                    TEAM_SUGGESTIONS
                                )
                            }
                            .executes {
                                try {
                                    commands.current().player.game.team(
                                        CiaArguments.sender(it),
                                        CiaArguments.teamId(it, "team")
                                    )
                                } catch (_: IllegalArgumentException) {
                                    commands.current().player.game.invalidTeam(
                                        CiaArguments.sender(it),
                                        it.getArgument("team", String::class.java),
                                    )
                                }
                                1
                            },
                )
                .executes {
                    commands.current().player.game.teamUsage(CiaArguments.sender(it))
                    1
                }

    private fun language(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("language")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_LANGUAGE)
                }
                .then(
                    CiaArguments.word("language")
                            .suggests { _, builder ->
                                CiaSuggestions.staticValues(
                                    builder,
                                    PLAYER_LANGUAGE_SUGGESTIONS
                                )
                            }
                            .executes {
                                commands.current().player.preference.language(
                                    CiaArguments.sender(it),
                                    it.getArgument("language", String::class.java),
                                )
                                1
                            },
                )
                .executes {
                    commands.current().player.preference.languageUsage(CiaArguments.sender(it))
                    1
                }

    private fun pref(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("pref")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_PREFERENCE)
                }
                .then(
                    Commands.literal("language")
                            .then(
                                CiaArguments.word("language")
                                        .suggests { _, builder ->
                                            CiaSuggestions.staticValues(
                                                builder,
                                                PLAYER_LANGUAGE_SUGGESTIONS
                                            )
                                        }
                                        .executes {
                                            commands.current().player.preference.preferenceLanguage(
                                                CiaArguments.sender(it),
                                                it.getArgument("language", String::class.java),
                                            )
                                            1
                                        },
                            )
                            .executes {
                                commands.current().player.preference.preferenceLanguageUsage(
                                    CiaArguments.sender(it)
                                )
                                1
                            },
                )
                .then(
                    Commands.literal("particles")
                            .then(
                                CiaArguments.word("enabled")
                                        .suggests { _, builder ->
                                            CiaSuggestions.staticValues(
                                                builder,
                                                PREFERENCE_BOOLEAN_SUGGESTIONS
                                            )
                                        }
                                        .executes {
                                            commands.current().player.preference.preferenceParticles(
                                                CiaArguments.sender(it),
                                                it.getArgument("enabled", String::class.java),
                                            )
                                            1
                                        },
                            )
                            .executes {
                                commands.current().player.preference.preferenceUsage(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .then(
                    Commands.literal("scoreboard")
                            .then(
                                CiaArguments.word("enabled")
                                        .suggests { _, builder ->
                                            CiaSuggestions.staticValues(
                                                builder,
                                                PREFERENCE_BOOLEAN_SUGGESTIONS
                                            )
                                        }
                                        .executes {
                                            commands.current().player.preference.preferenceScoreboard(
                                                CiaArguments.sender(it),
                                                it.getArgument("enabled", String::class.java),
                                            )
                                            1
                                        },
                            )
                            .executes {
                                commands.current().player.preference.preferenceUsage(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .then(
                    Commands.literal("reset")
                            .executes {
                                commands.current().player.preference.preferenceReset(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .executes {
                    commands.current().player.preference.preference(CiaArguments.sender(it))
                    1
                }

    private fun balance(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("balance")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_BALANCE)
                }
                .then(
                    CiaArguments.ciaKey("currency")
                            .suggests { _, builder ->
                                RegistrySuggestions.currencyIds(
                                    commands.current().currencies,
                                    builder
                                )
                            }
                            .executes {
                                commands.current().player.economy.balance(
                                    CiaArguments.sender(it),
                                    CiaArguments.currencyId(it, "currency")
                                )
                                1
                            },
                )
                .executes {
                    commands.current().player.economy.balance(CiaArguments.sender(it), null)
                    1
                }

    private fun store(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("store")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_STORE)
                }
                .then(
                    CiaArguments.ciaKey("store_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.storeIds(commands.current().stores, builder)
                            }
                            .executes {
                                commands.current().player.store.store(
                                    CiaArguments.sender(it),
                                    CiaArguments.storeId(it, "store_id")
                                )
                                1
                            },
                )
                .executes {
                    commands.current().player.store.defaultStore(CiaArguments.sender(it))
                    1
                }

    private fun particles(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("particles")
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.COMMAND_PARTICLES)
                }
                .then(
                    Commands.literal("off")
                            .executes {
                                commands.current().player.cosmetic.disableParticles(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .then(
                    Commands.literal("select")
                            .then(
                                CiaArguments.ciaKey("cosmetic_id")
                                        .suggests { _, builder ->
                                            RegistrySuggestions.cosmeticIds(
                                                commands.current().cosmetics,
                                                builder
                                            )
                                        }
                                        .executes {
                                            commands.current().player.cosmetic.selectParticle(
                                                CiaArguments.sender(it),
                                                CiaArguments.cosmeticId(it, "cosmetic_id"),
                                            )
                                            1
                                        },
                            ),
                )
                .executes {
                    commands.current().player.store.openParticleStore(CiaArguments.sender(it))
                    1
                }

}
