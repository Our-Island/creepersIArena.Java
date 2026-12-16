package top.ourisland.creepersiarena.core.command.tree

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.core.command.CommandAccess
import top.ourisland.creepersiarena.core.command.argument.CiaArguments
import top.ourisland.creepersiarena.core.command.permission.CiaPermissions
import top.ourisland.creepersiarena.core.command.suggestion.RegistrySuggestions

/**
 * Builds the /ciaa ability subtree.
 */
internal class AbilityAdminCommandTree(
    private val commands: CommandAccess,
) {

    fun build(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .requires {
                    CiaArguments.hasPermission(it, CiaPermissions.ADMIN_ABILITY)
                }
                .executes {
                    commands.current().admin.ability.abilityList(CiaArguments.sender(it))
                    1
                }
                .then(
                    Commands.literal("list")
                            .executes {
                                commands.current().admin.ability.abilityList(CiaArguments.sender(it))
                                1
                            },
                )
                .then(
                    Commands.literal("reload")
                            .executes {
                                commands.current().admin.ability.abilityReload(
                                    CiaArguments.sender(
                                        it
                                    )
                                )
                                1
                            },
                )
                .then(abilityInfo("info"))
                .then(abilityToggle("enable", true))
                .then(abilityToggle("disable", false))

    private fun abilityInfo(literal: String): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .then(
                    CiaArguments.ciaKey("ability_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.abilityIds(
                                    commands.current().abilityAdmin,
                                    builder
                                )
                            }
                            .executes {
                                commands.current().admin.ability.abilityInfo(
                                    CiaArguments.sender(it),
                                    CiaArguments.abilityId(it, "ability_id"),
                                )
                                1
                            },
                )
                .executes {
                    commands.current().admin.ability.abilityUsage(CiaArguments.sender(it))
                    1
                }

    private fun abilityToggle(
        literal: String,
        enabled: Boolean,
    ): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(literal)
                .then(
                    CiaArguments.ciaKey("ability_id")
                            .suggests { _, builder ->
                                RegistrySuggestions.abilityIds(
                                    commands.current().abilityAdmin,
                                    builder
                                )
                            }
                            .executes {
                                if (enabled) {
                                    commands.current().admin.ability.enableAbility(
                                        CiaArguments.sender(it),
                                        CiaArguments.abilityId(it, "ability_id"),
                                    )
                                } else {
                                    commands.current().admin.ability.disableAbility(
                                        CiaArguments.sender(it),
                                        CiaArguments.abilityId(it, "ability_id"),
                                    )
                                }
                                1
                            },
                )
                .executes {
                    commands.current().admin.ability.abilityUsage(CiaArguments.sender(it))
                    1
                }

}
