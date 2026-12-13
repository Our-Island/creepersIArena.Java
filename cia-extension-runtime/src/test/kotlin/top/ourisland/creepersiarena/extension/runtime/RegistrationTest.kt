package top.ourisland.creepersiarena.extension.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.GameEffect
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.kotlin.api.launchOnEnable
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

class RegistrationTest(@TempDir dataDirectory: Path) {

    private val registry = ExtensionRegistry(dataDirectory)
    private val owner = ExtensionId("test")
    private val namespace = Namespace("test")
    private val events = mutableListOf<String>()

    private class Missing : GameEffect

    private open inner class Provider : ICiaExtension {

        val descriptor = Descriptor(
            id = owner,
            namespace = namespace,
            name = "Test",
            version = "1",
            mainClass = javaClass.name,
            apiVersion = 2,
            ciaVersion = "1",
            order = LoadOrder.NORMAL,
            authors = emptyList(),
            required = emptyList(),
            optional = emptyList()
        )

        override fun onLoad(context: ExtensionContext): ExtensionDefinition {
            context.own { events += "release" }
            context.provide(String::class.java, "active")
            context.listen(String::class.java) { events += it }
            return ExtensionDefinition(emptyList(), emptyList())
        }

        override fun onEnable(context: ExtensionContext) {
            assertNull(registry.service(String::class.java))
            registry.publish("premature")
        }

        override fun onDisable(context: ExtensionContext) {
            events += "disable"
        }

    }

    @Test
    fun reportsInvalidContentTogetherWithoutPublishing() = runTest {
        val provider = object : Provider() {
            override fun onLoad(context: ExtensionContext): ExtensionDefinition {
                super.onLoad(context)
                context.provide(String::class.java, "duplicate")
                val key = ContentId(Namespace("foreign"), "skill")
                val job = JobDefinition(
                    key,
                    listOf(SkillSlot(key, 9), SkillSlot(key, 9)),
                    listOf(ItemTemplate("bad", 0, -1)),
                    listOf(GameModeId(key))
                )
                return ExtensionDefinition(
                    emptyList(), emptyList(),
                    requiredEffects = listOf(Missing::class.java),
                    jobs = listOf(job, job),
                    resources = listOf("../escape"),
                    settings = listOf(IntegerSetting("delay", 10, 0, -1))
                )
            }
        }

        val error = assertThrows<IllegalArgumentException> {
            registry.activate(provider.descriptor, provider)
        }
        listOf(
            "missing handler",
            "duplicate",
            "foreign namespace",
            "unknown mode",
            "unknown skill",
            "invalid item",
            "invalid hotbar",
            "schema",
            "resource",
            "services"
        ).forEach {
            assertTrue(
                it in error.message.orEmpty(),
                it
            )
        }
        assertEquals(0, registry.revision)
        assertNull(registry.service(String::class.java))
        registry.publish("late")
        assertEquals(listOf("release"), events)
    }

    @Test
    fun taskStartFailureCancelsEarlierWorkAndReleasesInReverse() = runTest {
        val provider = object : Provider() {
            override fun onEnable(context: ExtensionContext) {
                super.onEnable(context)
                context.own { events += "last" }
                repeat(2) {
                    context.task(object : ExtensionTask {
                        private val done = CompletableFuture<Void>()

                        override fun start(): CompletableFuture<Void> {
                            if (it == 1) error("start failed")
                            return done
                        }

                        override fun cancel() {
                            events += "cancel $it"
                            done.complete(null)
                        }
                    })
                }
            }
        }
        assertThrows<IllegalStateException> { registry.activate(provider.descriptor, provider) }
        assertEquals(
            listOf(
                "cancel 1",
                "cancel 0",
                "disable",
                "last",
                "release"
            ),
            events
        )
        assertEquals(0, registry.revision)
        assertFalse(registry.reserved(owner))
    }

    @Test
    fun unloadingWaitsForCoroutineCleanupBeforeDisabling() = runTest {
        val running = CompletableDeferred<Unit>()
        val provider = object : Provider() {
            override fun onEnable(context: ExtensionContext) {
                super.onEnable(context)
                context.launchOnEnable(StandardTestDispatcher(testScheduler)) {
                    try {
                        running.complete(Unit)
                        awaitCancellation()
                    } finally {
                        events += "stopped"
                    }
                }
            }
        }
        registry.activate(provider.descriptor, provider)
        running.await()
        assertEquals("active", registry.service(String::class.java))
        registry.publish("visible")
        registry.unload(owner)
        registry.publish("late")
        assertNull(registry.service(String::class.java))
        assertEquals(
            listOf(
                "visible",
                "stopped",
                "disable",
                "release"
            ), events
        )
    }

    @Test
    fun cleanupFailuresDoNotSkipRemainingResources() = runTest {
        val provider = object : Provider() {
            override fun onEnable(context: ExtensionContext) {
                context.own { error("close") }
            }

            override fun onDisable(context: ExtensionContext) =
                error("disable")
        }
        registry.activate(provider.descriptor, provider)
        val failure = assertThrows<IllegalStateException> { registry.unload(owner) }
        assertEquals("disable", failure.message)
        assertEquals("close", failure.suppressed.single().message)
        assertEquals(listOf("release"), events)
        assertFalse(registry.reserved(owner))
    }

}
