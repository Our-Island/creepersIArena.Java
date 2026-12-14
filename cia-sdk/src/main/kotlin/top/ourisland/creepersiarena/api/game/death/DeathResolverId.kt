package top.ourisland.creepersiarena.api.game.death

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId

@JvmRecord
data class DeathResolverId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        "DeathResolverId[key=$key]"

    companion object {

        @JvmStatic
        fun parse(raw: String): DeathResolverId =
            DeathResolverId(ContentId.parse(raw))

    }

}
