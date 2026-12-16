package top.ourisland.creepersiarena.core.command

import com.mojang.brigadier.tree.CommandNode
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CommandTreeRegistrationTest {

    @Test
    fun buildsOnlyTheCurrentPlayerAndAdminRoots() {
        val roots = roots()
        val player = roots.playerRoot().build()
        val admin = roots.adminRoot(ADMIN_ROOT_LITERAL).build()
        assertEquals("cia", player.name)
        assertEquals("ciaa", admin.name)
        assertEquals(
            setOf(
                "help",
                "join",
                "leave",
                "job",
                "team",
                "language",
                "pref",
                "balance",
                "store",
                "particles",
            ),
            childNames(player),
        )
        assertEquals(
            setOf(
                "help",
                "game",
                "ability",
                "database",
                "economy",
                "store",
                "language",
                "reload",
                "extension",
                "config",
            ),
            childNames(admin),
        )
    }

    @Test
    fun retainsEveryGroupedCommandPath() {
        val roots = roots()
        val player = roots.playerRoot().build()
        val admin = roots.adminRoot(ADMIN_ROOT_LITERAL).build()
        assertChildren(
            player.getChild("pref"),
            setOf("language", "particles", "scoreboard", "reset"),
        )
        assertChildren(player.getChild("particles"), setOf("off", "select"))
        assertChildren(
            admin.getChild("game"),
            setOf(
                "mode",
                "arena",
                "skip",
                "cooldown",
                "regen",
                "mutation",
                "entrance",
            ),
        )
        assertChildren(
            admin.getChild("ability"),
            setOf("list", "reload", "info", "enable", "disable"),
        )
        assertChildren(
            admin.getChild("database"),
            setOf("status", "ping", "tables"),
        )
        assertChildren(
            admin.getChild("economy"),
            setOf("balance", "give", "take", "set"),
        )
        assertChildren(
            admin.getChild("extension"),
            setOf("list", "info", "dump"),
        )
        assertChildren(
            admin.getChild("config"),
            setOf("get", "list", "set", "reload"),
        )
    }

    @Test
    fun doesNotReintroduceRemovedCompatibilityPaths() {
        assertTrue(PLAYER_ROOT_ALIASES.isEmpty())
        assertTrue(ADMIN_ROOT_ALIASES.isEmpty())
        val roots = roots()
        val player = roots.playerRoot().build()
        val admin = roots.adminRoot(ADMIN_ROOT_LITERAL).build()
        assertNull(player.getChild("admin"))
        assertNull(player.getChild("preference"))
        assertNull(admin.getChild("mode"))
        assertNull(admin.getChild("arena"))
        assertNull(admin.getChild("skip"))
        assertNull(admin.getChild("cooldown"))
        assertNull(admin.getChild("regen"))
        assertNull(admin.getChild("mutation"))
        assertNull(admin.getChild("entrance"))
        assertNull(admin.getChild("extensions"))
    }

    private fun roots() =
        CiaCommandRoots(
            CommandAccess({ false }) { error("Building command trees must not require active gameplay") },
        )

    private fun childNames(node: CommandNode<*>) =
        node.children.map { it.name }.toSet()

    private fun assertChildren(node: CommandNode<*>, expected: Set<String>) {
        assertEquals(expected, childNames(node))
    }

}
