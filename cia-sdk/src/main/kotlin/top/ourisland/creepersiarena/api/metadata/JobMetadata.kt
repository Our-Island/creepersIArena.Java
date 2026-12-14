package top.ourisland.creepersiarena.api.metadata

import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.job.JobId

@JvmRecord
data class JobMetadata(
    val id: JobId,
    val enabledByDefault: Boolean
) {

    companion object {

        @JvmStatic
        fun of(type: Class<*>): JobMetadata {
            val def = checkNotNull(type.getAnnotation(CiaJobDef::class.java)) {
                "Missing @CiaJobDef on ${type.name}"
            }
            return JobMetadata(JobId.parse(def.id), def.enabledByDefault)
        }

    }

}
