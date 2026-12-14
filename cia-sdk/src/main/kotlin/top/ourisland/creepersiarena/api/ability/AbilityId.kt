package top.ourisland.creepersiarena.api.ability

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class AbilityId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): AbilityId =
            AbilityId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): AbilityId =
            AbilityId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): AbilityId =
            AbilityId(ContentId(namespace, path))

    }

}
