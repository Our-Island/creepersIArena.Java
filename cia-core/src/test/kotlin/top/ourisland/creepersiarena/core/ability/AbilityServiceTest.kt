package top.ourisland.creepersiarena.core.ability

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.game.arena.ArenaId
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import java.nio.file.Path
import kotlin.io.path.writeText

class AbilityServiceTest {

    @Test
    fun restrictionsPrecedePolicyGrantsAndProviderEditsAreIsolated(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ """
            game:
              abilities:
                core:
                  sample:
                    enabled: true
                    default-active: false
                    modes:
                      cia:
                        battle:
                          phases: [ playing ]
                    arenas:
                      hall:
                        enabled: true
            """.trimIndent()
        )
        val namespaces = NamespaceRegistry()
        val owner = namespaces.coreOwner()
        val service = AbilityService(LoggerFactory.getLogger(javaClass), file, { null }, namespaces)
        val id = AbilityId.parse("core:sample")
        val context = AbilityContext.builder()
            .modeId(GameModeId.parse("cia:battle"))
            .arenaId(ArenaId("hall"))
        val playing = context.phase("playing").build()
        val waiting = context.phase("waiting").build()
        assertTrue(service.isEnabled(id, playing))
        assertFalse(service.isEnabled(id, waiting))
        assertFalse(service.isEnabled(id, null))
        assertFalse(service.isEnabled(AbilityId.parse("core:absent"), playing))

        service.config(id).section()!!.set("enabled", false)
        val calls = mutableListOf<Int>()
        service.registerPolicy(owner) { _, _ ->
            calls.add(1)
            AbilityDecision.ALLOW
        }
        assertTrue(service.isEnabled(id, null))
        service.setAdminEnabled(id, false)
        assertFalse(service.isEnabled(id, playing))
        service.setAdminEnabled(id, true)
        service.registerPolicy(owner) { _, _ -> error("broken policy") }
        service.registerPolicy(owner) { _, _ ->
            calls.add(2)
            AbilityDecision.ALLOW
        }
        assertFalse(service.isEnabled(id, playing))
        assertEquals(listOf(1, 1), calls)
        service.clearOwner(owner)
        assertTrue(service.isEnabled(id, playing))
        assertFalse(service.isEnabled(id, null))
    }

}
