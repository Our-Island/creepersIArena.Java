package top.ourisland.creepersiarena.api.identity;

import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

/**
 * Marker for a domain-specific globally namespaced resource identifier.
 */
public interface CiaResourceId {

    default Namespace namespace() {
        return key().namespace();
    }

    ContentId key();

    default String path() {
        return key().path();
    }

    default String asString() {
        return key().asString();
    }

}
