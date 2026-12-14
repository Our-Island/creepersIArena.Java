package top.ourisland.creepersiarena.api.skill

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class SkillId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): SkillId =
            SkillId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): SkillId =
            SkillId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): SkillId =
            SkillId(ContentId(namespace, path))

    }

}
