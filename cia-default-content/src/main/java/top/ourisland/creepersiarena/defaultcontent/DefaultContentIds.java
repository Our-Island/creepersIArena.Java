package top.ourisland.creepersiarena.defaultcontent;

import top.ourisland.creepersiarena.game.api.ContentId;
import top.ourisland.creepersiarena.game.api.Namespace;

public final class DefaultContentIds {

    public static final String EXTENSION_ID = "cia-default-content";
    public static final String NAMESPACE_VALUE = "cia";
    public static final Namespace NAMESPACE = new Namespace(NAMESPACE_VALUE);

    private DefaultContentIds() {
    }

    public static ContentId key(String path) {
        return new ContentId(NAMESPACE, path);
    }

}
