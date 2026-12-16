package top.ourisland.creepersiarena.core.command.permission

import org.bukkit.Bukkit
import org.bukkit.permissions.Permission
import org.bukkit.permissions.PermissionDefault
import org.bukkit.plugin.Plugin

object CiaPermissions {

    const val COMMAND = "creepersiarena.command"
    const val COMMAND_JOIN = "creepersiarena.command.join"
    const val COMMAND_LEAVE = "creepersiarena.command.leave"
    const val COMMAND_JOB = "creepersiarena.command.job"
    const val COMMAND_TEAM = "creepersiarena.command.team"
    const val COMMAND_LANGUAGE = "creepersiarena.command.language"
    const val COMMAND_PREFERENCE = "creepersiarena.command.preference"
    const val COMMAND_BALANCE = "creepersiarena.command.balance"
    const val COMMAND_STORE = "creepersiarena.command.store"
    const val COMMAND_PARTICLES = "creepersiarena.command.particles"
    const val ADMIN = "creepersiarena.command.admin"
    const val ADMIN_GAME = "creepersiarena.command.admin.game"
    const val ADMIN_MODE = "creepersiarena.command.admin.mode"
    const val ADMIN_ARENA = "creepersiarena.command.admin.arena"
    const val ADMIN_SKIP = "creepersiarena.command.admin.skip"
    const val ADMIN_COOLDOWN = "creepersiarena.command.admin.cooldown"
    const val ADMIN_REGENERATION = "creepersiarena.command.admin.regeneration"
    const val ADMIN_MUTATION = "creepersiarena.command.admin.mutation"
    const val ADMIN_ABILITY = "creepersiarena.command.admin.ability"
    const val ADMIN_DATABASE = "creepersiarena.command.admin.database"
    const val ADMIN_ECONOMY = "creepersiarena.command.admin.economy"
    const val ADMIN_STORE = "creepersiarena.command.admin.store"
    const val ADMIN_ENTRANCE = "creepersiarena.command.admin.entrance"
    const val ADMIN_LANGUAGE = "creepersiarena.command.admin.language"
    const val ADMIN_RELOAD = "creepersiarena.command.admin.reload"
    const val ADMIN_EXTENSION = "creepersiarena.command.admin.extension"
    const val ADMIN_CONFIG = "creepersiarena.command.admin.config"

    val playerChildNodes = listOf(
        COMMAND_JOIN,
        COMMAND_LEAVE,
        COMMAND_JOB,
        COMMAND_TEAM,
        COMMAND_LANGUAGE,
        COMMAND_PREFERENCE,
        COMMAND_BALANCE,
        COMMAND_STORE,
        COMMAND_PARTICLES,
    )

    val adminChildNodes = listOf(
        ADMIN_GAME,
        ADMIN_MODE,
        ADMIN_ARENA,
        ADMIN_SKIP,
        ADMIN_COOLDOWN,
        ADMIN_REGENERATION,
        ADMIN_MUTATION,
        ADMIN_ABILITY,
        ADMIN_DATABASE,
        ADMIN_ECONOMY,
        ADMIN_STORE,
        ADMIN_ENTRANCE,
        ADMIN_LANGUAGE,
        ADMIN_RELOAD,
        ADMIN_EXTENSION,
        ADMIN_CONFIG,
    )

    val allNodes = buildList {
        add(COMMAND)
        addAll(playerChildNodes)
        add(ADMIN)
        addAll(adminChildNodes)
    }

    fun registerAll(plugin: Plugin) {
        val playerRoot = ensure(COMMAND, PermissionDefault.TRUE)
        playerChildNodes.forEach { node ->
            addChild(
                playerRoot,
                ensure(node, PermissionDefault.TRUE)
            )
        }
        val adminRoot = ensure(ADMIN, PermissionDefault.OP)
        adminChildNodes.forEach { node -> addChild(adminRoot, ensure(node, PermissionDefault.OP)) }
        plugin.slF4JLogger.info(
            "Registered permissions (programmatic): command tree, admin tree.",
        )
    }

    private fun ensure(node: String, def: PermissionDefault): Permission {
        val existing = Bukkit.getPluginManager().getPermission(node)
        if (existing != null) {
            existing.setDefault(def)
            return existing
        }
        val created = Permission(node, def)
        Bukkit.getPluginManager().addPermission(created)
        return created
    }

    private fun addChild(parent: Permission, child: Permission) {
        parent.children[child.name] = true
        parent.recalculatePermissibles()
    }

}
