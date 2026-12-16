package top.ourisland.creepersiarena.core.job.skill.runtime

import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.identity.RegisteredComponent
import top.ourisland.creepersiarena.paper.api.JobSkills

class SkillRegistry(
    namespaces: NamespaceRegistry,
    private val jobOwnerLookup: (JobId) -> RegistrationOwner?,
) : JobSkills {

    private val skills = OwnedRegistry<SkillId, ISkillDefinition>(namespaces)

    @Synchronized
    fun replaceAllRegistered(
        values: Collection<RegisteredComponent<SkillId, ISkillDefinition>>,
    ) {
        val snapshot = java.util.List.copyOf(values)
        snapshot.forEach {
            SkillRegistrationValidator.validate(
                it.owner,
                it.value,
                jobOwnerLookup
            )
        }
        skills.replaceAllValidated(snapshot)
    }

    @Synchronized
    fun register(owner: RegistrationOwner, skill: ISkillDefinition) {
        SkillRegistrationValidator.validate(owner, skill, jobOwnerLookup)
        skills.register(owner, skill.id(), skill)
    }

    @Synchronized
    fun registerAll(
        owner: RegistrationOwner,
        values: Collection<ISkillDefinition>,
    ) {
        val snapshot = java.util.List.copyOf(values)
        validateAll(owner, snapshot)
        skills.registerAll(
            owner,
            snapshot.map { OwnedRegistry.Registration(it.id(), it) },
        )
    }

    @Synchronized
    fun validateAll(
        owner: RegistrationOwner,
        values: Collection<ISkillDefinition>,
    ) {
        val snapshot = java.util.List.copyOf(values)
        snapshot.forEach {
            SkillRegistrationValidator.validate(
                owner,
                it,
                jobOwnerLookup
            )
        }
        skills.validateAll(
            owner,
            snapshot.map { OwnedRegistry.Registration(it.id(), it) },
        )
    }

    @Synchronized
    fun clear() {
        skills.clear()
    }

    @Synchronized
    fun clearOwner(owner: RegistrationOwner) {
        skills.clearOwner(owner)
    }

    @Synchronized
    override fun skillsOf(job: JobId): List<ISkillDefinition> {
        return skills.entries().map { it.value }
                .filter { it.jobId() == job }
                .sortedWith(compareBy({ it.uiSlot() }, { it.id().asString() }))
    }

    @Synchronized
    fun ownerOf(skillId: SkillId): RegistrationOwner? =
        skills.get(skillId)?.owner

    @Synchronized
    fun registeredSkills(): List<RegisteredComponent<SkillId, ISkillDefinition>> =
        skills.entries()

}
