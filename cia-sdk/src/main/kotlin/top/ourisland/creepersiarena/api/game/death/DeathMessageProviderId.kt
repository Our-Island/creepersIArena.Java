package top.ourisland.creepersiarena.api.game.death

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId

@JvmRecord
data class DeathMessageProviderId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        "DeathMessageProviderId[key=$key]"

    companion object {

        @JvmStatic
        fun parse(raw: String): DeathMessageProviderId =
            DeathMessageProviderId(ContentId.parse(raw))

    }

}
