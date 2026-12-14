package top.ourisland.creepersiarena.core.command;

import com.mojang.brigadier.tree.CommandNode;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;

import java.lang.reflect.Proxy;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CommandTreeRegistrationTest {

    @Test
    void buildsOnlyTheCurrentPlayerAndAdminRoots() {
        var roots = roots();

        var player = roots.playerRoot().build();
        var admin = roots.adminRoot(CiaCommandConstants.ADMIN_ROOT_LITERAL).build();

        assertEquals("cia", player.getName());
        assertEquals("ciaa", admin.getName());
        assertEquals(
                Set.of(
                        "help",
                        "join",
                        "leave",
                        "job",
                        "team",
                        "language",
                        "pref",
                        "balance",
                        "store",
                        "particles"
                ), childNames(player)
        );
        assertEquals(
                Set.of(
                        "help",
                        "game",
                        "ability",
                        "database",
                        "economy",
                        "store",
                        "language",
                        "reload",
                        "extension",
                        "config"
                ), childNames(admin)
        );
    }

    private static CiaCommandRoots roots() {
        var plugin = (Plugin) Proxy.newProxyInstance(
                Plugin.class.getClassLoader(),
                new Class<?>[]{Plugin.class},
                (_, method, _) -> {
                    if (method.getName().equals("getSLF4JLogger")) {
                        return LoggerFactory.getLogger(CommandTreeRegistrationTest.class);
                    }
                    throw new AssertionError(method);
                }
        );
        return new CiaCommandRoots(new BootstrapRuntime(plugin, () -> fail("Unexpected reload")));
    }

    private static Set<String> childNames(CommandNode<?> node) {
        assertNotNull(node);
        return node.getChildren().stream()
                .map(CommandNode::getName)
                .collect(Collectors.toSet());
    }

    @Test
    void retainsEveryGroupedCommandPath() {
        var roots = roots();
        var player = roots.playerRoot().build();
        var admin = roots.adminRoot(CiaCommandConstants.ADMIN_ROOT_LITERAL).build();

        assertChildren(
                player.getChild("pref"),
                Set.of("language", "particles", "scoreboard", "reset")
        );
        assertChildren(player.getChild("particles"), Set.of("off", "select"));
        assertChildren(
                admin.getChild("game"),
                Set.of("mode", "arena", "skip", "cooldown", "regen", "mutation", "entrance")
        );
        assertChildren(
                admin.getChild("ability"),
                Set.of("list", "reload", "info", "enable", "disable")
        );
        assertChildren(admin.getChild("database"), Set.of("status", "ping", "tables"));
        assertChildren(admin.getChild("economy"), Set.of("balance", "give", "take", "set"));
        assertChildren(admin.getChild("extension"), Set.of("list", "info", "dump"));
        assertChildren(admin.getChild("config"), Set.of("get", "list", "set", "reload"));
    }

    private static void assertChildren(CommandNode<?> node, Set<String> expected) {
        assertEquals(expected, childNames(node));
    }

    @Test
    void doesNotReintroduceRemovedCompatibilityPaths() {
        assertTrue(CiaCommandConstants.PLAYER_ROOT_ALIASES.isEmpty());
        assertTrue(CiaCommandConstants.ADMIN_ROOT_ALIASES.isEmpty());

        var roots = roots();
        var player = roots.playerRoot().build();
        var admin = roots.adminRoot(CiaCommandConstants.ADMIN_ROOT_LITERAL).build();

        assertNull(player.getChild("admin"));
        assertNull(player.getChild("preference"));
        assertNull(admin.getChild("mode"));
        assertNull(admin.getChild("arena"));
        assertNull(admin.getChild("skip"));
        assertNull(admin.getChild("cooldown"));
        assertNull(admin.getChild("regen"));
        assertNull(admin.getChild("mutation"));
        assertNull(admin.getChild("entrance"));
        assertNull(admin.getChild("extensions"));
    }

}
