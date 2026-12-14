package top.ourisland.creepersiarena.api.extension.processor

import top.ourisland.creepersiarena.api.annotation.CiaJobDef
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef
import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo
import java.io.IOException
import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.annotation.processing.SupportedAnnotationTypes
import javax.annotation.processing.SupportedOptions
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.util.ElementFilter
import javax.tools.Diagnostic
import javax.tools.StandardLocation

@SupportedAnnotationTypes(
    "top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo",
    "top.ourisland.creepersiarena.api.annotation.CiaJobDef",
    "top.ourisland.creepersiarena.api.annotation.CiaSkillDef"
)
@SupportedOptions(CiaExtensionInfoProcessor.OPTION_EXTENSION_VERSION)
class CiaExtensionInfoProcessor : AbstractProcessor() {

    companion object {

        const val OPTION_EXTENSION_VERSION = ExtensionMetadata.VERSION

    }

    private var generated = false

    override fun getSupportedSourceVersion(): SourceVersion =
        SourceVersion.latestSupported()

    override fun process(annotations: Set<TypeElement>, roundEnv: RoundEnvironment): Boolean {
        if (roundEnv.processingOver() || generated) return false

        val annotated = roundEnv.getElementsAnnotatedWith(CiaExtensionInfo::class.java)
        val entries = ElementFilter.typesIn(annotated)
        for (element in annotated - entries) {
            report(element, "@CiaExtensionInfo can only be applied to classes")
        }
        if (entries.isEmpty()) return false
        if (entries.size > 1) {
            entries.forEach {
                report(it, "Only one @CiaExtensionInfo entry point is allowed per extension module")
            }
            return true
        }

        val entry = entries.single()
        val info = entry.getAnnotation(CiaExtensionInfo::class.java)
        val errors = ExtensionMetadata.errors(info) + entryErrors(entry)
        errors.forEach { report(entry, it) }
        if (!validateComponents(roundEnv, info.namespace) || errors.isNotEmpty()) return true

        val main = processingEnv.elementUtils.getBinaryName(entry).toString()
        val version = processingEnv.options[OPTION_EXTENSION_VERSION]
        try {
            ExtensionMetadata.write(info, main, version) { path, content ->
                processingEnv.filer.createResource(StandardLocation.CLASS_OUTPUT, "", path)
                        .openWriter().use { it.write(content) }
            }
            generated = true
        } catch (cause: IOException) {
            report(entry, "Failed to generate CIA extension metadata: ${cause.message}")
        }
        return true
    }

    private fun entryErrors(entry: TypeElement): List<String> = buildList {
        if (entry.kind != ElementKind.CLASS) add("@CiaExtensionInfo target must be a class")
        if (Modifier.PUBLIC !in entry.modifiers) add("CIA extension entry point must be public")
        if (Modifier.ABSTRACT in entry.modifiers) {
            add("CIA extension entry point must not be abstract")
        }

        val constructors = ElementFilter.constructorsIn(entry.enclosedElements)
        val hasDefaultConstructor = constructors.isEmpty() || constructors.any {
            it.parameters.isEmpty() && Modifier.PUBLIC in it.modifiers
        }
        if (!hasDefaultConstructor) {
            add("CIA extension entry point must declare a public no-argument constructor")
        }

        val provider = ExtensionMetadata.PROVIDER
        val type = processingEnv.elementUtils.getTypeElement(provider)
        if (type == null) {
            add("Cannot resolve $provider")
        } else if (!processingEnv.typeUtils.isAssignable(entry.asType(), type.asType())) {
            add("CIA extension entry point must implement $provider")
        }
    }

    private fun validateComponents(round: RoundEnvironment, namespace: String): Boolean {
        val ids = ComponentIds(namespace)
        var valid = true

        fun check(element: Element, errors: List<String>) {
            if (errors.isNotEmpty()) valid = false
            errors.forEach { report(element, it) }
        }

        for (element in round.getElementsAnnotatedWith(CiaJobDef::class.java)) {
            val job = element.getAnnotation(CiaJobDef::class.java)
            check(element, ids.errors("job", job.id))
        }
        for (element in round.getElementsAnnotatedWith(CiaSkillDef::class.java)) {
            val skill = element.getAnnotation(CiaSkillDef::class.java)
            check(element, ids.errors("skill", skill.id, skill.job))
        }
        return valid
    }

    private fun report(element: Element, message: String) {
        processingEnv.messager.printMessage(Diagnostic.Kind.ERROR, message, element)
    }

}
