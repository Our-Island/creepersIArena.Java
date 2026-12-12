package top.ourisland.creepersiarena.extension.runtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.GameSession
import top.ourisland.creepersiarena.game.api.Namespace
import java.io.File
import java.util.*
import kotlinx.coroutines.Job

class ExtensionLoadingTest {

    @Test
    fun isolatedProvidersShareHostTypesAndBuildEquivalentDefinitions() {
        val definitions = System.getProperty("cia.samples")
                .split(File.pathSeparator)
                .map { file ->
                    val url = File(file).toURI().toURL()
                    CiaExtensionClassLoader(
                        arrayOf(url),
                        javaClass.classLoader,
                    ).use { loader ->
                        val extension = ServiceLoader.load(
                            ICiaExtension::class.java,
                            loader,
                        ).single()
                        assertSame(loader, extension.javaClass.classLoader)
                        for (shared in listOf(
                            Unit::class.java,
                            Job::class.java,
                            GameSession::class.java,
                        )) {
                            assertSame(shared, loader.loadClass(shared.name))
                        }

                        val context = object : ExtensionContext {

                            override fun owner() =
                                ExtensionId("example")

                            override fun namespace() =
                                Namespace("example")

                            override fun descriptor() =
                                Descriptor(
                                    owner(),
                                    namespace(),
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

                            override fun <T : Any> service(type: Class<T>): T? =
                                null

                            override fun own(resource: AutoCloseable) =
                                error("Unexpected resource")
                        }

                        val definition = extension.onLoad(context)
                        val skill = definition.skills.single()
                        listOf(
                            definition.modes.single().id(),
                            skill.id,
                            skill.cooldown,
                            skill.trigger,
                        )
                    }
                }

        assertEquals(2, definitions.size)
        assertEquals(definitions.first(), definitions.last())
    }

}
