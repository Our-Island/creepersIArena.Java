package top.ourisland.creepersiarena.core.extension.discovery

import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.metadata.JobMetadata
import top.ourisland.creepersiarena.api.metadata.SkillMetadata
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import java.lang.reflect.Modifier
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarFile

internal class AnnotationComponentScanner {

    fun scanInto(
        loader: ClassLoader,
        root: Path,
        basePackage: String,
        catalog: ComponentCatalog,
        owner: RegistrationOwner,
    ) {
        val types = names(root, basePackage.replace('.', '/') + "/")
                .sorted()
                .map {
                    Class.forName(it, false, loader)
                }
        types.forEach { type ->
            if (!type.isAnnotationPresent(CiaJobDef::class.java)) return@forEach
            val job = type.instantiate<IJob>()
            require(JobMetadata.of(type).id == job.id()) {
                "Annotated job id does not match runtime id on ${type.name}"
            }
            catalog.registerJob(owner, job)
        }
        types.forEach { type ->
            if (!type.isAnnotationPresent(CiaSkillDef::class.java)) return@forEach
            val skill = type.instantiate<ISkillDefinition>()
            val metadata = SkillMetadata.of(type)
            require(metadata.id == skill.id() && metadata.job == skill.jobId()) {
                "Annotated skill metadata does not match runtime metadata on ${type.name}"
            }
            catalog.registerSkill(owner, skill)
        }
    }

    private inline fun <reified T> Class<*>.instantiate(): T {
        require(
            T::class.java.isAssignableFrom(this) && !isInterface &&
                    !Modifier.isAbstract(modifiers) && !isAnonymousClass
        ) {
            "$name must be a concrete implementation of ${T::class.java.name}"
        }
        return getDeclaredConstructor().apply { isAccessible = true }.newInstance() as T
    }

    private fun names(root: Path, prefix: String): List<String> {
        val paths = if (Files.isDirectory(root)) {
            val start = root.resolve(prefix)
            if (!Files.exists(start)) return emptyList()
            Files.walk(start).use { stream ->
                stream.map { root.relativize(it).toString().replace('\\', '/') }.toList()
            }
        } else {
            JarFile(root.toFile()).use { jar ->
                jar.entries().asSequence()
                        .map { it.name }
                        .filter { it.startsWith(prefix) }
                        .toList()
            }
        }
        return paths
                .filter { it.endsWith(".class") && '$' !in it }
                .map { it.removeSuffix(".class").replace('/', '.') }
    }

}
