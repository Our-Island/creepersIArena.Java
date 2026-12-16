package top.ourisland.creepersiarena.core.game.mutation

import org.bukkit.configuration.ConfigurationSection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.game.mutation.IMutationEffect
import top.ourisland.creepersiarena.api.game.mutation.IMutationEffectContext
import top.ourisland.creepersiarena.api.game.mutation.MutationId
import top.ourisland.creepersiarena.api.game.mutation.MutationStartResult
import top.ourisland.creepersiarena.core.ability.AbilityContextFactory
import top.ourisland.creepersiarena.core.ability.AbilityGate
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.game.mutation.MutationTriggerResult.Kind
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.GameSessionId
import java.nio.file.Path
import kotlin.io.path.writeText

class MutationServiceTest {

    private var current: Creation? = null

    private fun match() =
        Creation(
            GameSessionId(java.util.UUID.randomUUID()),
            GameModeId.parse("cia:battle"),
            ArenaId("hall")
        )

    @Test
    fun failedStartCancellationExpiryAndGameLossResetExactlyOnce(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ "game: { abilities: { core: { mutation: { enabled: true, default-active: true } } } }"
        )
        val logger = LoggerFactory.getLogger(javaClass)
        val namespaces = NamespaceRegistry()
        val abilities = AbilityService(logger, file, null, namespaces)
        val gate = AbilityGate(abilities, AbilityContextFactory(null))
        val registry = MutationRegistry(logger, gate, namespaces)
        val service = MutationService(
            logger,
            { current },
            { null },
            { null },
            gate,
            registry
        )
        val resets = mutableListOf<Pair<Any, Boolean>>()
        val steps = mutableListOf<Int>()
        var fail = true
        registry.registerMutation(
            namespaces.coreOwner(),
            object : IMutationEffect {
                override fun type() =
                    MutationId.parse("core:test")

                override fun reload(effectSection: ConfigurationSection?, logger: Logger) =
                    Unit

                override fun enabled() =
                    true

                override fun logicalScale(context: IMutationEffectContext) =
                    2.5

                override fun start(context: IMutationEffectContext): MutationStartResult {
                    check(!fail)
                    return MutationStartResult(5)
                }

                override fun tick(context: IMutationEffectContext, syntheticSteps: Int) {
                    steps += syntheticSteps
                }

                override fun reset(
                    context: IMutationEffectContext,
                    reason: Any,
                    wasActive: Boolean
                ) {
                    resets += reason to wasActive
                }
            }
        )

        assertEquals(Kind.NO_ELIGIBLE_GAME, service.trigger().kind)
        current = match()
        assertEquals(Kind.FAILED, service.trigger().kind)
        fail = false
        assertEquals(Kind.STARTED, service.trigger().kind)
        service.tick()
        assertEquals(Kind.CANCELLED, service.trigger().kind)
        assertEquals(Kind.STARTED, service.trigger().kind)
        service.tick()
        service.nudge(3)
        assertEquals(listOf(2, 2), steps)
        assertEquals(1.0, service.gameSecondScale())
        assertEquals(Kind.STARTED, service.trigger().kind)
        current = null
        service.tick()
        service.tick()
        assertEquals(
            listOf(
                MutationResetReason.MANUAL to false,
                MutationResetReason.MANUAL to true,
                MutationResetReason.EXPIRED to true,
                MutationResetReason.NO_ELIGIBLE_GAME to true,
            ),
            resets,
        )
    }

}
