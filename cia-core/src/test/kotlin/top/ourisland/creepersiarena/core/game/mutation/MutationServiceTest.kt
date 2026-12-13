package top.ourisland.creepersiarena.core.game.mutation

import org.bukkit.Location
import org.bukkit.configuration.ConfigurationSection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.config.IArenaConfigView
import top.ourisland.creepersiarena.api.game.GameSession
import top.ourisland.creepersiarena.api.game.arena.ArenaId
import top.ourisland.creepersiarena.api.game.arena.ArenaInstance
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.game.mode.ModeLogic
import top.ourisland.creepersiarena.api.game.mutation.IMutationEffect
import top.ourisland.creepersiarena.api.game.mutation.IMutationEffectContext
import top.ourisland.creepersiarena.api.game.mutation.MutationId
import top.ourisland.creepersiarena.api.game.mutation.MutationStartResult
import top.ourisland.creepersiarena.api.region.Bounds2D
import top.ourisland.creepersiarena.api.region.Region2D
import top.ourisland.creepersiarena.api.testsupport.TestBukkit.world
import top.ourisland.creepersiarena.core.ability.AbilityContextFactory
import top.ourisland.creepersiarena.core.ability.AbilityGate
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.game.mutation.MutationTriggerResult.Kind
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.paper.api.ActiveGameView
import java.nio.file.Path
import kotlin.io.path.writeText

class MutationServiceTest {

    private val games = object : ActiveGameView {
        var current: GameSession? = null

        override fun active() =
            current

        override fun runtime() =
            null

        override fun <T : ModeLogic.Events> events(type: Class<T>): T? =
            null
    }

    private fun match(): GameSession {
        val mode = GameModeId.parse("cia:battle")
        val arena = ArenaInstance(
            ArenaId("hall"),
            "hall.name",
            mode,
            Location(null, 0.0, 64.0, 0.0),
            Region2D(world(), Bounds2D.of(0.0, 0.0, 10.0, 10.0)),
            emptyList(),
            emptyMap(),
            emptyMap(),
            IArenaConfigView.EMPTY,
        )
        return GameSession(mode, arena)
    }

    @Test
    fun failedStartCancellationExpiryAndGameLossResetExactlyOnce(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ "game: { abilities: { core: { mutation: { enabled: true, default-active: true } } } }"
        )
        val logger = LoggerFactory.getLogger(javaClass)
        val namespaces = NamespaceRegistry()
        val abilities = AbilityService(logger, file, { null }, namespaces)
        val gate = AbilityGate(abilities, AbilityContextFactory(logger) { null })
        val registry = MutationRegistry(logger, gate, namespaces)
        val service = MutationService(logger, games, gate, registry)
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

        assertEquals(Kind.NO_ELIGIBLE_GAME, service.trigger().kind())
        games.current = match()
        assertEquals(Kind.FAILED, service.trigger().kind())
        fail = false
        assertEquals(Kind.STARTED, service.trigger().kind())
        service.tick()
        assertEquals(Kind.CANCELLED, service.trigger().kind())
        assertEquals(Kind.STARTED, service.trigger().kind())
        service.tick()
        service.nudge(3)
        assertEquals(listOf(2, 2), steps)
        assertEquals(1.0, service.gameSecondScale())
        assertEquals(Kind.STARTED, service.trigger().kind())
        games.current = null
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
