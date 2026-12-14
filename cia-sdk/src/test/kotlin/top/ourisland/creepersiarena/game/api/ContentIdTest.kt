package top.ourisland.creepersiarena.game.api

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ContentIdTest {

    @Test
    fun parsesAndSerializesCanonicalIdsWithoutNormalization() {
        val key = ContentId.parse("my_extension:item-a/child_2")

        assertEquals("my_extension", key.namespace.value)
        assertEquals("item-a/child_2", key.path)
        assertEquals("my_extension:item-a/child_2", key.asString())
        assertEquals(key, ContentId.parse(key.asString()))
    }

    @Test
    fun rejectsBareMalformedAndNormalizedLookingIds() {
        listOf(
            "battle",
            ":battle",
            "cia:",
            "cia:a:b",
            "CIA:battle",
            "cia:item.path",
            "cia:item path"
        ).forEach { raw ->
            assertThrows<IllegalArgumentException> { ContentId.parse(raw) }
        }
    }

    @Test
    fun doesNotCollapseHyphensAndUnderscores() {
        val first = ContentId.parse("my_extension:item-a")
        val second = ContentId.parse("my-extension:item_a")

        assertNotEquals(first, second)
        assertEquals("my_extension:item-a", first.asString())
        assertEquals("my-extension:item_a", second.asString())
    }

}
