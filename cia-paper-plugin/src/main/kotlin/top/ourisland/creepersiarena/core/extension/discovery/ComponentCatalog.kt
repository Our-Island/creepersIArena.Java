package top.ourisland.creepersiarena.core.extension.discovery

import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistrationValidator

internal class ComponentCatalog(namespaces: NamespaceRegistry = NamespaceRegistry()) {

    private val jobs = OwnedRegistry<JobId, IJob>(namespaces)
    private val skills = OwnedRegistry<SkillId, ISkillDefinition>(namespaces)

    @Synchronized
    fun registerJob(owner: RegistrationOwner, job: IJob) {
        jobs.register(owner, job.id(), job)
    }

    @Synchronized
    fun registerSkill(owner: RegistrationOwner, skill: ISkillDefinition) {
        SkillRegistrationValidator.validate(owner, skill, ::ownerOfJob)
        skills.register(owner, skill.id(), skill)
    }

    @Synchronized
    fun validateComponents(
        owner: RegistrationOwner,
        discoveredJobs: List<IJob>,
        discoveredSkills: List<ISkillDefinition>,
    ) {
        jobs.validateAll(owner, discoveredJobs.map { OwnedRegistry.Registration(it.id(), it) })
        val proposed = discoveredJobs.mapTo(mutableSetOf()) { it.id() }
        discoveredSkills.forEach { skill ->
            SkillRegistrationValidator.validate(owner, skill) {
                if (it in proposed)
                    owner else ownerOfJob(it)
            }
        }
        skills.validateAll(owner, discoveredSkills.map {
            OwnedRegistry.Registration(it.id(), it)
        })
    }

    @Synchronized
    fun registerComponents(
        owner: RegistrationOwner,
        discoveredJobs: List<IJob>,
        discoveredSkills: List<ISkillDefinition>,
    ) {
        validateComponents(owner, discoveredJobs, discoveredSkills)
        jobs.registerAll(
            owner,
            discoveredJobs.map { OwnedRegistry.Registration(it.id(), it) }
        )
        skills.registerAll(
            owner,
            discoveredSkills.map { OwnedRegistry.Registration(it.id(), it) }
        )
    }

    fun ownerOfJob(id: JobId) =
        jobs.get(id)?.owner

    fun ownerOfSkill(id: SkillId) =
        skills.get(id)?.owner

    fun jobs() =
        jobs.values().toList()

    fun skills() =
        skills.values().toList()

    fun registeredJobs() =
        jobs.entries()

    fun registeredSkills() =
        skills.entries()

    fun clearOwner(owner: RegistrationOwner) {
        jobs.clearOwner(owner)
        skills.clearOwner(owner)
    }

}
