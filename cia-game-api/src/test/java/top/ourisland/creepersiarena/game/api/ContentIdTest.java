package top.ourisland.creepersiarena.game.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ContentIdTest {

    @Test
    void parsesAndSerializesCanonicalIdsWithoutNormalization() {
        var key = ContentId.parse("my_extension:item-a/child_2");

        assertEquals("my_extension", key.namespace().value());
        assertEquals("item-a/child_2", key.path());
        assertEquals("my_extension:item-a/child_2", key.asString());
        assertEquals(key, ContentId.parse(key.asString()));
    }

    @Test
    void rejectsBareMalformedAndNormalizedLookingIds() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse("battle")),
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse(":battle")),
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse("cia:")),
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse("cia:a:b")),
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse("CIA:battle")),
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse("cia:item.path")),
                () -> assertThrows(IllegalArgumentException.class, () -> ContentId.parse("cia:item path"))
        );
    }

    @Test
    void doesNotCollapseHyphensAndUnderscores() {
        var first = ContentId.parse("my_extension:item-a");
        var second = ContentId.parse("my-extension:item_a");

        assertNotEquals(first, second);
        assertEquals("my_extension:item-a", first.asString());
        assertEquals("my-extension:item_a", second.asString());
    }

}
