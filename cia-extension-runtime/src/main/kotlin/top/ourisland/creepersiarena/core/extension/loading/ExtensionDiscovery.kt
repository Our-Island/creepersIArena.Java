package top.ourisland.creepersiarena.core.extension.loading

import top.ourisland.creepersiarena.api.extension.CiaExtensionDescriptor
import top.ourisland.creepersiarena.api.identity.ExtensionId
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.extension.metadata.CiaExtensionDescriptorReader
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

@JvmRecord
internal data class ExtensionCandidate(
    val descriptor: CiaExtensionDescriptor,
    val jarPath: Path,
    val owner: RegistrationOwner
)

internal class ExtensionDiscovery(
    private val apiVersion: Int,
    private val runtimeVersion: String
) {

    private val reader = CiaExtensionDescriptorReader()

    fun read(path: Path): ExtensionCandidate {
        val descriptor = reader.read(path)
        validate(descriptor)
        val owner = RegistrationOwnerAuthority.issue(descriptor.id, descriptor.namespace)
        return ExtensionCandidate(descriptor, path, owner)
    }

    private fun validate(descriptor: CiaExtensionDescriptor) {
        if (descriptor.apiVersion != apiVersion)
            throw CiaExtensionLoadException(
                "Extension ${descriptor.id} uses descriptor API ${descriptor.apiVersion}, " +
                        "but this runtime requires $apiVersion"
            )

        val requirement = CiaVersionRequirement.parse(descriptor.ciaVersion)
        if (!requirement.accepts(runtimeVersion))
            throw CiaExtensionLoadException(
                "Extension ${descriptor.id} requires CreepersIArena $requirement, " +
                        "but the runtime version is $runtimeVersion"
            )
    }

    fun scan(directory: Path): List<ExtensionCandidate> = try {
        Files.list(directory).use { paths ->
            resolve(
                paths.filter { it.isRegularFile() && it.name.endsWith(".cia.jar") }
                        .sorted()
                        .toList()
            )
        }
    } catch (failure: IOException) {
        throw CiaExtensionLoadException("Cannot list extensions in $directory", failure)
    }

    fun resolve(paths: List<Path>): List<ExtensionCandidate> {
        val errors = mutableListOf<String>()
        val candidates = linkedMapOf<ExtensionId, ExtensionCandidate>()
        for (path in paths) {
            val candidate = try {
                read(path)
            } catch (failure: Exception) {
                errors += "$path: ${failure.message}"
                continue
            }
            val id = candidate.descriptor.id
            if (candidates.putIfAbsent(id, candidate) != null)
                errors += "Duplicate CIA extension id: $id"
        }

        val ordered = mutableListOf<ExtensionCandidate>()
        val visited = mutableSetOf<ExtensionId>()
        val visiting = linkedSetOf<ExtensionId>()

        fun visit(candidate: ExtensionCandidate) {
            val descriptor = candidate.descriptor
            val id = descriptor.id
            if (id in visited) return
            if (!visiting.add(id)) {
                val cycle = (visiting.toList() + id).joinToString(" -> ")
                errors += "Extension dependency cycle: $cycle"
                return
            }

            for (dependency in descriptor.dependencies) {
                val target = candidates[dependency.id]
                if (target != null) visit(target)
                else if (!dependency.optional)
                    errors += "Extension $id requires missing extension ${dependency.id}"
            }

            visiting.remove(id)
            visited += id
            ordered += candidate
        }

        candidates.values.sortedWith(
            compareBy({ it.descriptor.loadOrder }, { it.descriptor.id.value })
        ).forEach(::visit)

        if (errors.isNotEmpty())
            throw CiaExtensionLoadException(errors.sorted().joinToString("\n"))
        return ordered
    }

}
