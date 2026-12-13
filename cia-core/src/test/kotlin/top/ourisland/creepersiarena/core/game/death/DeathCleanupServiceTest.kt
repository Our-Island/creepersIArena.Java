package top.ourisland.creepersiarena.core.game.death

import org.bukkit.entity.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.game.death.DeathCleanupParticipantId
import top.ourisland.creepersiarena.api.game.death.IDeathCleanupParticipant
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.testsupport.TestBukkit.player
import top.ourisland.creepersiarena.core.ability.AbilityContextFactory
import top.ourisland.creepersiarena.core.ability.AbilityGate
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import java.nio.file.Path
import java.util.*
import kotlin.io.path.writeText

class DeathCleanupServiceTest {

    @Test
    fun gatesAndFailuresRespectParticipantOrder(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ """
            game:
              abilities:
                core:
                  death_cleanup_participants:
                    enabled: true
                    default-active: true
            """.trimIndent()
        )
        val logger = LoggerFactory.getLogger(javaClass)
        val namespaces = NamespaceRegistry()
        val abilities = AbilityService(logger, file, { null }, namespaces)
        val registry = DeathResolutionRegistry(namespaces)
        val cleanup = DeathCleanupService(
            logger,
            PlayerSessionStore(),
            DamageAttributionStore(),
            registry,
            AbilityGate(abilities, AbilityContextFactory(logger) { null }),
        )
        val calls = mutableListOf<String>()
        fun register(name: String, participant: IDeathCleanupParticipant) {
            registry.registerCleanupParticipant(
                namespaces.coreOwner(), DeathCleanupParticipantId.parse("core:$name"), participant,
            )
        }
        register("first") { calls += "first" }
        register("denied", object : IDeathCleanupParticipant {
            override fun abilityId() = AbilityId.parse("core:unavailable")

            override fun cleanupAfterDeath(player: Player) {
                calls += "denied"
            }
        })
        register("broken") {
            calls += "broken"
            error("Failed to clean up")
        }
        register("last") { calls += "last" }

        val victim = player(UUID.randomUUID())
        cleanup.notifyParticipants(victim)
        abilities.setAdminEnabled(CoreAbilities.DEATH_CLEANUP_PARTICIPANTS, false)
        cleanup.notifyParticipants(victim)
        assertEquals(listOf("first", "broken", "last"), calls)
    }

}
