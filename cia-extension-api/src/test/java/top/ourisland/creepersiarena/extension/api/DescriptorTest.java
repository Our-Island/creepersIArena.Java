package top.ourisland.creepersiarena.extension.api;

import org.junit.jupiter.api.Test;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DescriptorTest {

    @Test
    void copiesAuthorsAndDependencyLists() {
        var authors = new ArrayList<>(List.of("Alice"));
        var required = new ArrayList<>(List.of(new ExtensionId("base")));
        var optional = new ArrayList<>(List.of(new ExtensionId("integration")));

        var descriptor = new Descriptor(
                new ExtensionId("sample"),
                new Namespace("sample"),
                "Sample",
                "1.0.0",
                "com.example.SampleExtension",
                Descriptor.CURRENT_API_VERSION,
                "[0.1.0,0.2.0)",
                LoadOrder.NORMAL,
                authors,
                required,
                optional
        );

        authors.add("Mallory");
        required.add(new ExtensionId("late"));
        optional.clear();

        assertEquals(List.of("Alice"), descriptor.getAuthors());
        assertEquals(List.of(new ExtensionId("base")), descriptor.getRequired());
        assertEquals(List.of(new ExtensionId("integration")), descriptor.getOptional());
        assertEquals(new Namespace("sample"), descriptor.getNamespace());
        assertThrows(UnsupportedOperationException.class, () -> descriptor.getAuthors().add("Bob"));
        assertThrows(UnsupportedOperationException.class, () -> descriptor.getRequired().clear());
    }

    @Test
    @SuppressWarnings("DataFlowIssue")
    void rejectsNullRequiredFields() {
        assertThrows(
                NullPointerException.class,
                () -> new Descriptor(
                        null,
                        new Namespace("sample"),
                        "Name",
                        "1.0.0",
                        "com.example.Main",
                        Descriptor.CURRENT_API_VERSION,
                        "0.1.0",
                        LoadOrder.NORMAL,
                        List.of(),
                        List.of(),
                        List.of()
                )
        );
    }

}
