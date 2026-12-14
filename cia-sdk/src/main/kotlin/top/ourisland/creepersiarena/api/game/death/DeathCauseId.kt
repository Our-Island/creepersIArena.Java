package top.ourisland.creepersiarena.api.game.death

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace

@JvmRecord
data class DeathCauseId(override val key: ContentId) : CiaResourceId {

    override fun toString(): String =
        asString()

    companion object {

        @JvmStatic
        fun parse(raw: String): DeathCauseId =
            DeathCauseId(ContentId.parse(raw))

        @JvmStatic
        fun of(key: ContentId): DeathCauseId =
            DeathCauseId(key)

        @JvmStatic
        fun of(namespace: Namespace, path: String): DeathCauseId =
            DeathCauseId(ContentId(namespace, path))

        @JvmStatic
        fun accident(path: String): DeathCauseId =
            of(Namespace.CORE, "accident/$path")

        @JvmStatic
        fun combat(path: String): DeathCauseId =
            of(Namespace.CORE, "combat/$path")

        @JvmStatic
        fun skill(skillId: SkillId): DeathCauseId =
            of(skillId.namespace(), "skill/${skillId.path()}")

        @JvmStatic
        fun custom(namespace: Namespace, path: String): DeathCauseId =
            of(namespace, path)

    }

}
