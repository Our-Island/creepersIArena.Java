package top.ourisland.creepersiarena.core.ability

import org.bukkit.configuration.InvalidConfigurationException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.player.DisabledRespawn
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.io.path.writeText

class AbilityServiceTest {

    @Test
    fun onlyReloadCallbacksSeePendingSettings(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(/* language=YAML */ "game: {abilities: {core: {sample: {enabled: true}}}}")
        val namespaces = NamespaceRegistry()
        val service = AbilityService(
            LoggerFactory.getLogger(javaClass),
            file,
            null,
            namespaces
        )
        val sample = AbilityId.parse("core:sample")
        val observed = mutableListOf<Boolean>()
        service.registerAbility(
            namespaces.coreOwner(),
            object : IAbility {
                override val id = sample

                override fun reload(view: IAbilityConfigView?) {
                    if (requireNotNull(view).enabled(false)) return
                    observed += service.config(id).enabled(false)
                    observed += CompletableFuture
                            .supplyAsync {
                                service.config(id).enabled(false)
                            }
                            .get(5, TimeUnit.SECONDS)
                    view.section?.set("enabled", true)
                }
            }
        )

        file.writeText(/* language=YAML */ "game: {abilities: {core: {sample: {enabled: false}}}}")
        service.reloadProviders()

        assertEquals(listOf(false, true), observed)
        assertFalse(service.config(sample).enabled(false))
    }

    @Test
    fun rollbackRestoresThePublishedProviderSettingsWithoutReadingDisk(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(/* language=YAML */ "game: {abilities: {core: {sample: {enabled: true}}}}")
        val namespaces = NamespaceRegistry()
        val service = AbilityService(
            LoggerFactory.getLogger(javaClass),
            file,
            null,
            namespaces
        )
        val id = AbilityId.parse("core:sample")
        var enabled = false
        service.registerAbility(
            namespaces.coreOwner(),
            object : IAbility {
                override val id = id

                override fun reload(view: IAbilityConfigView?) {
                    enabled = requireNotNull(view).enabled(false)
                }
            }
        )
        val restore = service.checkpoint()
        file.writeText(/* language=YAML */ "game: {}")
        service.reloadProviders()
        assertFalse(enabled)

        file.writeText(/* language=YAML */ "game: [")
        restore()
        assertTrue(enabled)
        assertTrue(service.config(id).enabled(false))
    }

    @Test
    fun invalidYamlAndProviderFailureKeepThePreviousAbilitySettings(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(/* language=YAML */ "game: {abilities: {core: {sample: {enabled: true}}}}")
        val namespaces = NamespaceRegistry()
        val service = AbilityService(LoggerFactory.getLogger(javaClass), file, null, namespaces)
        val id = AbilityId.parse("core:sample")
        var enabled = false
        service.registerAbility(
            namespaces.coreOwner(),
            object : IAbility {
                override val id = id

                override fun reload(view: IAbilityConfigView?) {
                    enabled = requireNotNull(view).enabled(false)
                    assertEquals(enabled, service.config(id).enabled(false))
                    check(enabled) { "Provider rejected candidate" }
                }
            }
        )

        file.writeText(/* language=YAML */ "game: [")
        assertThrows(InvalidConfigurationException::class.java) { service.reload() }
        assertTrue(service.config(id).enabled(false))
        file.writeText(/* language=YAML */ "game: {}")
        assertThrows(IllegalStateException::class.java) { service.reload() }
        assertTrue(service.config(id).enabled(false))
        assertTrue(enabled)
    }

    @Test
    fun disabledCountdownUsesStrictFallbackAfterReload(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(/* language=YAML */ "game: {}")
        val service = AbilityService(
            LoggerFactory.getLogger(javaClass), file, null, NamespaceRegistry()
        )

        fun fallback() =
            service.config(CoreAbilities.RESPAWN_COUNTDOWN).disabledRespawn()

        fun reload(value: String) {
            file.writeText(
                /* language=YAML */ """
                game:
                  abilities:
                    core:
                      respawn_countdown:
                        settings:
                          disabled-fallback: "$value"
                """.trimIndent()
            )
            service.reload()
        }

        assertEquals(DisabledRespawn.IMMEDIATE_RESPAWN, fallback())
        reload(" spectate ")
        assertEquals(DisabledRespawn.SPECTATE, fallback())
        reload("Hub")
        assertEquals(DisabledRespawn.HUB, fallback())
        listOf(" ", "keep").forEach {
            reload(it)
            assertThrows(IllegalArgumentException::class.java) { fallback() }
        }
    }

    @Test
    fun sessionRulesIntersectPhaseListsAndSurviveReload(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ """
            game:
              abilities:
                core:
                  sample:
                    enabled: true
                    modes:
                      cia:
                        steal:
                          enabled: true
                          phases: [ tour, selection ]
                    arenas:
                      hall:
                        phases: [ selection, playing ]
                      other:
                        phases: [ playing ]
            """.trimIndent()
        )
        val service = AbilityService(
            LoggerFactory.getLogger(javaClass), file, null, NamespaceRegistry()
        )
        val id = AbilityId.parse("core:sample")
        val context = AbilityContext.builder().modeId(GameModeId.parse("cia:steal"))
        val hall = context.arenaId(ArenaId("hall")).build()
        val rule = service.rules(hall).getValue(id)
        assertEquals(AbilityDecision.ALLOW, rule.at("selection"))
        listOf(null, "tour", "playing").forEach {
            assertEquals(AbilityDecision.DENY, rule.at(it))
        }
        val other = service.rules(context.arenaId(ArenaId("other")).build()).getValue(id)
        assertEquals(AbilityDecision.DENY, other.at("playing"))
        assertEquals(AbilityDecision.DENY, other.at("selection"))
        service.setAdminEnabled(id, false)
        assertEquals(
            AbilityDecision.DENY,
            service.rules(hall).getValue(id).at("selection")
        )
        service.setAdminEnabled(id, true)
        file.writeText(/* language=YAML */ "game: {}")
        service.reload()
        assertTrue(service.rules(hall).isEmpty())
        assertEquals(AbilityDecision.ALLOW, rule.at("selection"))
    }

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
        val service = AbilityService(LoggerFactory.getLogger(javaClass), file, null, namespaces)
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

        service.config(id).section!!.set("enabled", false)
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
