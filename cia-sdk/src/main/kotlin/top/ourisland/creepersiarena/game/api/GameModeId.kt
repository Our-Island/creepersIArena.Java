package top.ourisland.creepersiarena.game.api

import top.ourisland.creepersiarena.api.identity.CiaResourceId

@JvmRecord
data class GameModeId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): GameModeId =
            GameModeId(ContentId.parse(raw))

    }

}
