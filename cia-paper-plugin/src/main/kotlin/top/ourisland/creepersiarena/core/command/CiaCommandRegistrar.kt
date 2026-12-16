package top.ourisland.creepersiarena.core.command

import io.papermc.paper.command.brigadier.Commands

/**
 * Registers the current player and admin command roots.
 */
internal object CiaCommandRegistrar {

    fun register(bindings: CommandAccess, commands: Commands) {
        val roots = CiaCommandRoots(bindings)

        commands.register(
            roots.playerRoot().build(),
            "CreepersIArena player commands",
            PLAYER_ROOT_ALIASES
        )

        commands.register(
            roots.adminRoot(ADMIN_ROOT_LITERAL).build(),
            "CreepersIArena admin commands",
            ADMIN_ROOT_ALIASES
        )

    }

}
