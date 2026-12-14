package top.ourisland.creepersiarena.api.job

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class JobId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): JobId =
            JobId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): JobId =
            JobId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): JobId =
            JobId(ContentId(namespace, path))

    }

}
