package top.ourisland.creepersiarena.paper

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PaperPluginResourceTest {

    @Test
    fun paperPluginYamlDeclaresPaperEntrypointsAndOptionalLuckPerms() {
        val yaml = requireNotNull(javaClass.getResourceAsStream("/paper-plugin.yml"))
                .bufferedReader().use { it.readText() }
        assertTrue(
            yaml.contains("main: top.ourisland.creepersiarena.CreepersIArena"),
        )
        assertTrue(
            yaml.contains(
                "bootstrapper: top.ourisland.creepersiarena.core.bootstrap.paper.CiaPaperBootstrap",
            ),
        )
        assertTrue(
            yaml.contains(
                "loader: top.ourisland.creepersiarena.core.bootstrap.paper.CiaPaperLoader",
            ),
        )
        assertTrue(yaml.contains("LuckPerms:"))
        assertTrue(yaml.contains("required: false"))
    }

}
