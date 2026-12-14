package top.ourisland.creepersiarena.api.game.death

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId

@JvmRecord
data class DeathCleanupParticipantId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        "DeathCleanupParticipantId[key=$key]"

    companion object {

        @JvmStatic
        fun parse(raw: String): DeathCleanupParticipantId =
            DeathCleanupParticipantId(ContentId.parse(raw))

    }

}
