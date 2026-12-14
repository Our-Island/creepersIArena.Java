package top.ourisland.creepersiarena.extension.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.game.api.Namespace

class DescriptorTest {

    @Test
    fun copiesAuthorsAndDependencyLists() {
        val authors = mutableListOf("Alice")
        val required = mutableListOf(ExtensionId("base"))
        val optional = mutableListOf(ExtensionId("integration"))
        val descriptor = Descriptor(
            ExtensionId("sample"),
            Namespace("sample"),
            "Sample",
            "1.0.0",
            "com.example.SampleExtension",
            Descriptor.CURRENT_API_VERSION,
            "[0.1.0,0.2.0)",
            LoadOrder.NORMAL,
            authors,
            required,
            optional
        )

        authors += "Mallory"
        required += ExtensionId("late")
        optional.clear()

        assertEquals(listOf("Alice"), descriptor.authors)
        assertEquals(listOf(ExtensionId("base")), descriptor.required)
        assertEquals(listOf(ExtensionId("integration")), descriptor.optional)
        assertEquals(Namespace("sample"), descriptor.namespace)
        assertThrows<UnsupportedOperationException> {
            (descriptor.authors as MutableList).add("Bob")
        }
        assertThrows<UnsupportedOperationException> {
            (descriptor.required as MutableList).clear()
        }
    }

}
