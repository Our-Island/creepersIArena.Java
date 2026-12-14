package top.ourisland.creepersiarena.extension.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.*
import top.ourisland.creepersiarena.game.api.player.SessionData
import top.ourisland.creepersiarena.game.api.player.SessionKey
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager
import top.ourisland.creepersiarena.kotlin.api.launchOnEnable
import java.nio.file.Path
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest

class RegistrationTest(@TempDir dataDirectory: Path) {

    private val connections = PlayerLifecycleManager()
    private val registry = ExtensionRegistry(dataDirectory, connections = connections)
    private val owner = ExtensionId("test")
    private val events = mutableListOf<String>()

    private class Missing : GameEffect

    private open inner class Provider(
        id: ExtensionId = owner,
        required: List<ExtensionId> = emptyList(),
    ) : ICiaExtension {

        val descriptor = Descriptor(
            id = id,
            namespace = Namespace(id.value),
            name = "Test",
            version = "1",
            mainClass = javaClass.name,
            apiVersion = 2,
            ciaVersion = "1",
            order = LoadOrder.NORMAL,
            authors = emptyList(),
            required = required,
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
    fun registrationReleasesPlayerDataOnRollbackAndUnload() = runTest {
        val player = PlayerId(UUID.randomUUID())
        val connection = connections.connect(player)
        lateinit var key: SessionKey<String>
        var fail = true
        val provider = object : Provider() {
            override fun onLoad(context: ExtensionContext): ExtensionDefinition {
                val data = context.requireService(SessionData::class.java)
                assertEquals(connection, data.current(player))
                key = data.key("selection", String::class.java)
                assertNull(key[connection])
                assertTrue(key.put(connection, "active"))
                return super.onLoad(context)
            }

            override fun onEnable(context: ExtensionContext) {
                check(!fail)
            }

            override fun onDisable(context: ExtensionContext) {
                assertEquals("active", key[connection])
            }
        }
        assertThrows<IllegalStateException> { registry.activate(provider.descriptor, provider) }
        val retired = key
        assertNull(retired[connection])
        fail = false
        registry.activate(provider.descriptor, provider)
        assertNull(registry.service(SessionData::class.java))
        assertFalse(retired.put(connection, "stale"))
        assertEquals("active", key[connection])
        registry.unload(owner)
        assertNull(key[connection])
        assertFalse(key.put(connection, "stale"))
    }

    @Test
    fun dependentSeesPreparedServiceBeforeTheBatchIsPublished() = runTest {
        val first = Provider()
        val second = object : Provider(ExtensionId("second"), listOf(owner)) {
            override fun onLoad(context: ExtensionContext) =
                ExtensionDefinition(emptyList(), emptyList())

            override fun onEnable(context: ExtensionContext) {
                val value = checkNotNull(context.service(String::class.java))
                assertNull(registry.definition(owner))
                context.provide(CharSequence::class.java, value)
            }
        }

        registry.activate(listOf(first.descriptor to first, second.descriptor to second))
        assertEquals(1, registry.revision)
        assertEquals("active", registry.service(CharSequence::class.java))
        registry.publish("visible")
        assertEquals(listOf("visible"), events)
        registry.unload(second.descriptor.id)
        assertNull(registry.service(CharSequence::class.java))
        assertEquals("active", registry.service(String::class.java))
        registry.unload(owner)
    }

    @Test
    fun failedBatchKeepsDependenciesPrivateAndDoesNotStartTasks() = runTest {
        val first = object : Provider() {
            override fun onEnable(context: ExtensionContext) {
                events += "enable"
                context.provide(
                    Runnable::class.java,
                    Runnable { events += "called" }
                )
                context.task(object : ExtensionTask {
                    override fun start(): CompletableFuture<Void> {
                        events += "started"
                        return CompletableFuture.completedFuture(null)
                    }

                    override fun cancel() =
                        Unit
                })
            }
        }
        val second = object : Provider(ExtensionId("second"), listOf(owner)) {
            override fun onLoad(context: ExtensionContext): ExtensionDefinition {
                events += "load second"
                context.own { events += "release second" }
                return ExtensionDefinition(emptyList(), emptyList())
            }

            override fun onEnable(context: ExtensionContext) {
                checkNotNull(context.service(Runnable::class.java)).run()
                assertNull(registry.service(Runnable::class.java))
                registry.publish("premature")
                error("failed enable")
            }

            override fun onDisable(context: ExtensionContext) {
                events += "disable second"
            }
        }

        val failure = assertThrows<IllegalStateException> {
            registry.activate(listOf(first.descriptor to first, second.descriptor to second))
        }
        assertEquals("failed enable", failure.message)
        assertEquals(0, registry.revision)
        assertNull(registry.definition(owner))
        assertFalse(registry.reserved(second.descriptor.id))
        assertEquals(
            listOf(
                "load second",
                "enable",
                "called",
                "disable second",
                "release second",
                "disable",
                "release",
            ),
            events,
        )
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
                    settings = listOf(
                        IntegerSetting(
                            "delay",
                            10,
                            0,
                            -1
                        )
                    )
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
    fun cancellingBeforeStartPreventsWorkAndAllowsRepeatedCancellation() = runTest {
        val provider = object : Provider() {
            override fun onEnable(context: ExtensionContext) {
                val cancelling = object : ExtensionContext by context {
                    override fun task(task: ExtensionTask) {
                        task.cancel()
                        task.cancel()
                        context.task(task)
                    }
                }
                cancelling.launchOnEnable(Dispatchers.Unconfined) { events += "unexpected" }
            }
        }

        registry.activate(provider.descriptor, provider)
        registry.unload(owner)
        assertEquals(listOf("disable", "release"), events)
    }

    @Test
    fun coroutineFailureDuringStartRollsBackRegistration() = runTest {
        val provider = object : Provider() {
            override fun onEnable(context: ExtensionContext) {
                context.launchOnEnable(Dispatchers.Unconfined) { error("start failed") }
            }
        }

        val failure = assertThrows<CompletionException> {
            registry.activate(provider.descriptor, provider)
        }
        assertEquals("start failed", failure.cause?.message)
        assertFalse(registry.reserved(owner))
        assertEquals(listOf("disable", "release"), events)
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
