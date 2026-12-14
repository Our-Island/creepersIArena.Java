package top.ourisland.creepersiarena.core.job

import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.identity.RegisteredComponent

class JobManager(namespaces: NamespaceRegistry = NamespaceRegistry()) {

    private val jobs = OwnedRegistry<JobId, IJob>(namespaces)

    val allJobIds: List<JobId>
        get() = java.util.List.copyOf(registeredJobs().map { it.id() })

    val allJobs: Collection<IJob>
        get() = jobs.values()

    fun clear() =
        jobs.clear()

    fun register(owner: RegistrationOwner, job: IJob) =
        jobs.register(owner, job.id(), job)

    fun validateAll(owner: RegistrationOwner, values: Collection<IJob>) =
        jobs.validateAll(owner, values.registrations())

    fun registerAll(owner: RegistrationOwner, values: Collection<IJob>) =
        jobs.registerAll(owner, values.registrations())

    private fun Collection<IJob>.registrations() =
        map { OwnedRegistry.Registration(it.id(), it) }

    fun replaceAllRegistered(entries: Collection<RegisteredComponent<JobId, IJob>>) =
        jobs.replaceAllValidated(entries)

    fun clearOwner(owner: RegistrationOwner) =
        jobs.clearOwner(owner)

    fun getJob(id: JobId?) =
        getRegisteredJob(id)?.value()

    fun getRegisteredJob(id: JobId?) =
        id?.let(jobs::get)

    fun registeredJobs(): List<RegisteredComponent<JobId, IJob>> =
        jobs.entries()

    fun ownerOf(id: JobId?) =
        getRegisteredJob(id)?.owner()

}
