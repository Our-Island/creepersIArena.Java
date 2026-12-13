package top.ourisland.creepersiarena.api.extension.processor

import com.google.devtools.ksp.*
import com.google.devtools.ksp.processing.*
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.annotation.CiaModeDef
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo

class ExtensionProcessorProvider : SymbolProcessorProvider {

    override fun create(environment: SymbolProcessorEnvironment): SymbolProcessor =
        ExtensionProcessor(environment)

}

@OptIn(KspExperimental::class)
private class ExtensionProcessor(
    private val environment: SymbolProcessorEnvironment
) : SymbolProcessor {

    private var generated = false

    override fun process(resolver: Resolver): List<KSAnnotated> {
        if (generated) return emptyList()

        val entry = findSingleEntry(resolver) ?: return emptyList()
        val info = entry
                .getAnnotationsByType(CiaExtensionInfo::class)
                .single()

        val errors = validate(entry, info, resolver)
        if (errors.isNotEmpty()) {
            errors.forEach { environment.logger.error(it, entry) }
            return emptyList()
        }

        generateFiles(entry, info)
        generated = true
        return emptyList()
    }

    private fun findSingleEntry(resolver: Resolver): KSClassDeclaration? {
        val entries = resolver
                .getSymbolsWithAnnotation(CiaExtensionInfo::class.java.name)
                .toList()
        if (entries.isEmpty())
            return null

        val entry = entries.singleOrNull() as? KSClassDeclaration
        if (entry == null) {
            environment.logger.error("Expected one @CiaExtensionInfo class per extension module")
        }
        return entry
    }

    private fun validate(
        entry: KSClassDeclaration,
        info: CiaExtensionInfo,
        resolver: Resolver
    ): List<String> = buildList {
        addAll(ExtensionMetadata.errors(info, EXPECTED_API_VERSION))
        validateEntryClass(entry)
        validateComponentIds(info.namespace, resolver)
    }

    private fun MutableList<String>.validateEntryClass(entry: KSClassDeclaration) {
        val isConcreteTopLevelClass = entry.classKind == ClassKind.CLASS
                && entry.isPublic()
                && !entry.isAbstract()
                && entry.parentDeclaration == null
        if (!isConcreteTopLevelClass) {
            add("Expected a public concrete top-level extension class")
        }

        val hasPublicNoArgConstructor = entry
                .getConstructors()
                .any { constructor ->
                    constructor.isPublic() && constructor.parameters.all { it.hasDefault }
                }
        if (!hasPublicNoArgConstructor) {
            add("A public no-argument constructor is required")
        }

        val implementsProvider = entry
                .getAllSuperTypes()
                .any {
                    it.declaration.qualifiedName?.asString() == ExtensionMetadata.PROVIDER
                }
        if (!implementsProvider) {
            add("Extension must implement ${ExtensionMetadata.PROVIDER}")
        }
    }

    private fun MutableList<String>.validateComponentIds(namespace: String, resolver: Resolver) {
        val ids = ComponentIds(namespace)
        resolver.annotations<CiaJobDef>()
                .forEach {
                    addAll(ids.errors("job", it.id))
                }
        resolver.annotations<CiaModeDef>()
                .forEach {
                    addAll(ids.errors("mode", it.id))
                }
        resolver.annotations<CiaSkillDef>()
                .forEach {
                    addAll(ids.errors("skill", it.id, it.job))
                }
    }

    private fun generateFiles(entry: KSClassDeclaration, info: CiaExtensionInfo) {
        val main = requireNotNull(entry.qualifiedName).asString()
        val version = environment.options[ExtensionMetadata.VERSION]

        writeResource(
            ExtensionMetadata.DESCRIPTOR,
            ExtensionMetadata.descriptor(info, main, version)
        )
        writeResource(
            "META-INF/services/${ExtensionMetadata.PROVIDER}",
            "$main\n"
        )
    }

    private fun writeResource(path: String, content: String) {
        environment.codeGenerator
                .createNewFileByPath(Dependencies.ALL_FILES, path, "")
                .bufferedWriter()
                .use { it.write(content) }
    }

    private inline fun <reified T : Annotation> Resolver.annotations(): Sequence<T> =
        getSymbolsWithAnnotation(T::class.java.name)
                .flatMap {
                    it.getAnnotationsByType(T::class)
                }

    private companion object {

        const val EXPECTED_API_VERSION = 2

    }

}
