package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.api.game.death.DeathMessageLabel
import top.ourisland.creepersiarena.api.game.death.StandardDeathCauses
import top.ourisland.creepersiarena.game.api.Namespace
import java.nio.file.Path
import kotlin.io.path.writeText

class BuiltinDeathMessageCatalogTest {

    @Test
    fun loadsStandardAndDefaultContentMessagePools() {
        val catalog = BuiltinDeathMessageCatalog.load(null, javaClass.classLoader)
        assertTrue(
            catalog.templates(StandardDeathCauses.VOID, true)
                    .any { it.startsWith("{label}") && "{killer}" in it },
        )
        assertTrue(
            catalog.templates(StandardDeathCauses.CONTACT, false)
                    .any { it.startsWith("{suicide}") && "扎" in it },
        )
        assertTrue(
            catalog.templates(DefaultContentDeathCauses.creeperExplosionEnemy, true)
                    .any { it.startsWith("{label}") && "苦力怕" in it },
        )
    }

    @Test
    fun fallsBackToGenericPoolForUnknownCause() {
        val catalog = BuiltinDeathMessageCatalog.load(null, javaClass.classLoader)
        assertEquals(
            catalog.templates(StandardDeathCauses.GENERIC, true),
            catalog.templates(
                DeathCauseId.custom(
                    Namespace("external-addon"),
                    "skill/example/custom"
                ),
                true,
            ),
        )
    }

    @Test
    fun labelsAreLoadedFromCatalog() {
        val catalog = BuiltinDeathMessageCatalog.load(null, javaClass.classLoader)
        assertEquals(
            "双杀",
            catalog.label(DeathMessageLabel.DOUBLE_KILL).text,
        )
        assertEquals(
            "gold",
            catalog.label(DeathMessageLabel.DOUBLE_KILL).color,
        )
        assertEquals("死亡", catalog.namedLabel("death", "死亡").text)
        assertEquals("误杀", catalog.namedLabel("friendly_fire", "误杀").text)
    }

    @Test
    fun defaultCatalogUsesCoreForStandardAndCiaForDefaultContentCauses() {
        val yaml = YamlConfiguration().apply { loadFromString(bundledYaml()) }
        val messages = checkNotNull(yaml.getConfigurationSection("messages"))
        val standardIds = setOf(
            StandardDeathCauses.GENERIC.asString(),
            StandardDeathCauses.CONTACT.asString(),
            StandardDeathCauses.DIRECT_HIT.asString(),
            StandardDeathCauses.VOID.asString(),
            StandardDeathCauses.FIRE.asString(),
            StandardDeathCauses.FALL.asString(),
            StandardDeathCauses.DROWNING.asString(),
        )
        val messageIds = messages.getKeys(false)
        assertTrue(messageIds.containsAll(standardIds))
        messageIds.filterNot { it in standardIds }
                .forEach { id -> assertTrue(id.startsWith("cia:"), id) }
    }

    private fun bundledYaml(): String =
        checkNotNull(javaClass.classLoader.getResource("default-content/death-messages.yml")).readText()

    @Test
    fun rejectsLegacyCiaNamespaceForStandardPools(@TempDir tempDir: Path) {
        val legacyYaml = bundledYaml().replace("core:accident/", "cia:accident/")
        val file = tempDir.resolve("death-messages.yml")
        file.writeText(legacyYaml)
        val exception = assertThrows<IllegalArgumentException> {
            BuiltinDeathMessageCatalog.load(
                file,
                javaClass.classLoader
            )
        }
        assertTrue(
            StandardDeathCauses.GENERIC.asString() in exception.message.orEmpty(),
        )
        assertTrue(
            StandardDeathCauses.CONTACT.asString() in exception.message.orEmpty(),
        )
    }

}
