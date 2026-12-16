package top.ourisland.creepersiarena.core.config

import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.game.api.ContentId

object LangKeyResolver {

    fun skillName(skill: ISkillDefinition): String =
        "${skillBase(skill)}.name"

    fun skillBase(skill: ISkillDefinition): String =
        skillBase(skill.id(), skill.jobId())

    fun skillBase(skillId: SkillId, jobId: JobId): String {
        require(skillId.namespace() == jobId.namespace()) {
            "Skill ${skillId.asString()} and job ${jobId.asString()} must share a namespace"
        }

        val skillPath = skillId.path()
        val jobPath = jobId.path()
        val prefix = "$jobPath/"
        require(skillPath.startsWith(prefix) && skillPath.length > prefix.length) {
            "Skill ${skillId.asString()} must be nested below job ${jobId.asString()}"
        }

        val localPath = skillPath.removePrefix(prefix).replace('/', '.')
        return "cia.job.${translationSegment(jobId.key)}.skill.$localPath"
    }

    fun jobName(jobId: JobId): String =
        "${jobBase(jobId)}.name"

    fun jobBase(jobId: JobId): String =
        "cia.job.${translationSegment(jobId.key)}"

    private fun translationSegment(key: ContentId): String {
        val path = key.path.replace('/', '.')
        return if (key.namespace.value == "cia") path else "${key.namespace.value}.$path"
    }

}
