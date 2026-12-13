package top.ourisland.creepersiarena.extension.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import top.ourisland.creepersiarena.content.dsl.ContentBuilder
import top.ourisland.creepersiarena.content.dsl.content
import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.*
import java.io.File
import java.nio.file.Path
import java.util.*
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest

class ExtensionLoadingTest(@TempDir dataDirectory: Path) {

    private val session = GameSessionId(UUID.randomUUID())
    private val owner = ExtensionId("example")
    private val registry = ExtensionRegistry(dataDirectory)
    private val effectId = EffectId(session, 1, 0)

    private fun descriptor(extension: ICiaExtension) =
        Descriptor(
            owner,
            Namespace("example"),
            "Example",
            "1",
            extension.javaClass.name,
            2,
            "*",
            LoadOrder.NORMAL,
            emptyList(),
            emptyList(),
            emptyList(),
        )

    @Test
    fun isolatedProvidersShareHostTypesAndRunTheirOwnEffects() = runTest {
        val definitions = System.getProperty("cia.samples")
                .split(File.pathSeparator)
                .map { file ->
                    val url = File(file).toURI().toURL()
                    CiaExtensionClassLoader(
                        arrayOf(url),
                        javaClass.classLoader
                    ).use {
                        val extension = ServiceLoader.load(
                            ICiaExtension::class.java,
                            it
                        ).single()

                        assertSame(it, extension.javaClass.classLoader)
                        listOf(
                            Unit::class.java,
                            Job::class.java,
                            GameSession::class.java
                        ).forEach { shared ->
                            assertSame(
                                shared,
                                it.loadClass(shared.name)
                            )
                        }

                        registry.activate(descriptor(extension), extension)
                        val definition = checkNotNull(registry.definition(owner))
                        val skill = definition.skills.single()
                        val mode = definition.modes.single()
                        val command = skill.executor.command(PlayerId(UUID.randomUUID()))
                        val effect = firstEffect(mode, command)
                        val completion = registry.dispatch(effectId, effect)
                        assertSame(it, completion?.javaClass?.classLoader)
                        registry.unload(owner)
                        assertNull(registry.definition(owner))
                        assertThrows<IllegalStateException> { registry.dispatch(effectId, effect) }

                        val job = definition.jobs.single()
                        assertEquals(
                            job.id,
                            skill.job
                        )
                        assertEquals(
                            skill.id,
                            job.skills.single().skill
                        )
                        assertEquals(
                            mode.id(),
                            job.modes.single()
                        )
                        listOf(
                            mode.id(),
                            job.id,
                            job.skills,
                            skill.id,
                            skill.cooldown,
                            skill.trigger
                        )
                    }
                }

        assertEquals(2, definitions.size)
        assertEquals(definitions.first(), definitions.last())
    }

    private fun <S : GameState> firstEffect(
        mode: GameModeDefinition<S>,
        command: GameCommand,
    ): GameEffect {
        val logic = mode.createSession(
            Creation(
                session,
                mode.id(),
                ArenaId("test")
            )
        )
        val state = logic.initialState()
        val before = logic.snapshot(state, 0)
        val input = Envelope(
            CommandId(UUID.randomUUID()),
            session,
            0,
            before.phase(),
            null,
            command
        )
        val next = logic.reduce(state, input)

        assertTrue(next.accepted)
        assertEquals(0L, before.revision())
        assertFalse(logic.reduce(next.state, input.copy(command = Other)).accepted)
        return next.effects.single()
    }

    private data object Other : GameCommand

    private data object Work : GameEffect

    private val log = mutableListOf<String>()
    private val finished = CompletableFuture<GameCommand?>()

    @Test
    fun publishedContentIsIndependentOfLaterBuilderChanges() = runTest {
        lateinit var builder: ContentBuilder
        val extension = object : ICiaExtension by Provider() {
            override fun onLoad(context: ExtensionContext) =
                context.content {
                    builder = this
                    effect<Work> { _, _ -> finished }
                }
        }

        registry.activate(descriptor(extension), extension)
        val definition = checkNotNull(registry.definition(owner))
        builder.skill(
            "late",
            ContentId(Namespace("core"), "use"),
            GameTicks(1)
        ) { Other }
        assertTrue(definition.skills.isEmpty())
        assertThrows<UnsupportedOperationException> {
            (definition.effects as MutableList).clear()
        }
        registry.unload(owner)
    }

    private inner class Provider(val fail: Boolean = false) : ICiaExtension {

        override fun onLoad(context: ExtensionContext): ExtensionDefinition {
            context.own { log += "load" }
            val binding = EffectBinding(Work::class.java) { _, _ ->
                check(Thread.currentThread().contextClassLoader === javaClass.classLoader)
                finished
            }

            return ExtensionDefinition(
                emptyList(),
                emptyList(),
                listOf(binding)
            )
        }

        override fun onEnable(context: ExtensionContext) {
            assertNull(registry.definition(owner))
            context.own { log += "enable" }
            if (fail) error("activation failed")
        }

        override fun onDisable(context: ExtensionContext) {
            log += "disable"
        }

    }

    @Test
    fun failedActivationRollsBackResourcesBeforeReusingNamespace() = runTest {
        val broken = Provider(fail = true)
        assertThrows<IllegalStateException> {
            registry.activate(
                descriptor(broken),
                broken
            )
        }
        assertNull(registry.definition(owner))
        assertEquals(
            listOf("disable", "enable", "load"),
            log
        )
        assertThrows<IllegalStateException> {
            registry.dispatch(
                effectId,
                Work
            )
        }

        val replacement = Provider()
        registry.activate(descriptor(replacement), replacement)
        registry.unload(owner)
    }

    @Test
    fun timeoutReservesTheNamespaceUntilWorkActuallyFinishes() = runTest {
        val extension = Provider()
        registry.activate(descriptor(extension), extension)
        val pending = async(start = CoroutineStart.UNDISPATCHED) {
            registry.dispatch(effectId, Work)
        }

        assertThrows<TimeoutCancellationException> { registry.unload(owner) }
        assertThrows<IllegalArgumentException> {
            registry.activate(descriptor(extension), extension)
        }
        assertTrue(log.isEmpty())

        finished.complete(null)
        pending.await()
        registry.unload(owner)
        assertEquals(listOf("disable", "enable", "load"), log)
    }

    @Test
    fun unloadingRejectsNewWorkAndDrainsEvenWhenTheCallerWasCancelled() = runTest {
        val extension = Provider()
        registry.activate(descriptor(extension), extension)
        val pending = launch(start = CoroutineStart.UNDISPATCHED) {
            registry.dispatch(effectId, Work)
        }
        pending.cancelAndJoin()
        val unloading = launch(start = CoroutineStart.UNDISPATCHED) { registry.unload(owner) }

        assertNull(registry.definition(owner))
        assertThrows<IllegalStateException> { registry.dispatch(effectId, Work) }
        assertFalse(unloading.isCompleted)
        assertTrue(log.isEmpty())
        finished.complete(null)
        unloading.join()
        assertEquals(
            listOf(
                "disable",
                "enable",
                "load"
            ), log
        )
    }

}
