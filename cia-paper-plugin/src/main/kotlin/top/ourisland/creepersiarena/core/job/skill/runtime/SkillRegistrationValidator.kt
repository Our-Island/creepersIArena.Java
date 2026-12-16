package top.ourisland.creepersiarena.core.job.skill.runtime

import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.ISkillDefinition

object SkillRegistrationValidator {

    fun validate(
        owner: RegistrationOwner,
        skill: ISkillDefinition,
        jobOwnerLookup: (JobId) -> RegistrationOwner?,
    ) {
        val skillId = skill.id()
        val jobId = skill.jobId()
        val namespace = owner.namespace()
        require(skillId.namespace() == namespace) {
            "Skill $skillId must use owner namespace ${namespace.value}"
        }
        require(jobId.namespace() == namespace) {
            "Skill $skillId cannot target job $jobId outside owner namespace ${namespace.value}"
        }
        val prefix = "${jobId.path()}/"
        require(skillId.path().startsWith(prefix) && skillId.path().length > prefix.length) {
            "Skill $skillId must be a child path of job $jobId (expected $prefix<skill>)"
        }
        val registered = requireNotNull(jobOwnerLookup(jobId)) {
            "Skill $skillId references unregistered job $jobId"
        }
        require(registered === owner) {
            "Skill $skillId and job $jobId must be registered by the same owner; " +
                    "skill owner=$owner, job owner=$registered"
        }
    }

}
