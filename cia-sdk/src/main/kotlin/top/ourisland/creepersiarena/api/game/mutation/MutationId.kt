package top.ourisland.creepersiarena.api.game.mutation

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class MutationId(override val key: ContentId) : CiaResourceId {

    val isNone: Boolean
        get() = this == NONE

    override fun toString(): String =
        asString()

    companion object {

        @JvmField
        val NONE = parse("core:none")

        @JvmStatic
        fun parse(raw: String): MutationId =
            MutationId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): MutationId =
            MutationId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): MutationId =
            MutationId(ContentId(namespace, path))

    }

}
