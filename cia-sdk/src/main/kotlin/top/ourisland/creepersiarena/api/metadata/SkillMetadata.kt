package top.ourisland.creepersiarena.api.metadata

import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.api.skill.SkillType

@JvmRecord
data class SkillMetadata(
    val id: SkillId,
    val job: JobId,
    val type: SkillType,
    val slot: Int,
    val defaultCooldown: Int
) {

    companion object {

        @JvmStatic
        fun of(type: Class<*>): SkillMetadata {
            val def = checkNotNull(type.getAnnotation(CiaSkillDef::class.java)) {
                "Missing @CiaSkillDef on ${type.name}"
            }
            return SkillMetadata(
                SkillId.parse(def.id),
                JobId.parse(def.job),
                def.type,
                def.slot,
                def.defaultCooldown
            )
        }

    }

}
