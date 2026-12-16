package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

internal object DefaultContentIds {

    const val EXTENSION_ID = "cia-default-content"

    const val NAMESPACE_VALUE = "cia"

    val NAMESPACE = Namespace(NAMESPACE_VALUE)

    fun key(path: String): ContentId =
        ContentId(NAMESPACE, path)

}
