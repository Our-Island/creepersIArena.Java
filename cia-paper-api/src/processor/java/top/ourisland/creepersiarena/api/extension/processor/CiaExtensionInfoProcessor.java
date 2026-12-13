package top.ourisland.creepersiarena.api.extension.processor;

import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.api.annotation.CiaModeDef;
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef;
import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedOptions;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.tools.Diagnostic;
import javax.tools.StandardLocation;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Set;

@SupportedAnnotationTypes(
        {
                "top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo",
                "top.ourisland.creepersiarena.api.annotation.CiaJobDef",
                "top.ourisland.creepersiarena.api.annotation.CiaModeDef",
                "top.ourisland.creepersiarena.api.annotation.CiaSkillDef"
        }
)
@SupportedOptions(CiaExtensionInfoProcessor.OPTION_EXTENSION_VERSION)
public final class CiaExtensionInfoProcessor extends AbstractProcessor {

    public static final String OPTION_EXTENSION_VERSION = ExtensionMetadata.VERSION;

    private static final String LEGACY = "top.ourisland.creepersiarena.api.extension.ICiaExtension";

    private boolean generated;

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(
            Set<? extends TypeElement> annotations,
            RoundEnvironment roundEnv
    ) {
        if (roundEnv.processingOver() || generated) {
            return false;
        }

        var annotated = new ArrayList<TypeElement>();
        roundEnv.getElementsAnnotatedWith(CiaExtensionInfo.class)
                .forEach(element -> {
                    if (element instanceof TypeElement typeElement) {
                        annotated.add(typeElement);
                    } else {
                        error(element, "@CiaExtensionInfo can only be applied to classes");
                    }
                });

        if (annotated.isEmpty()) {
            return false;
        }

        if (annotated.size() > 1) {
            annotated
                    .forEach(element -> error(
                            element,
                            "Only one @CiaExtensionInfo entry point is allowed per extension module"
                    ));
            return true;
        }

        var mainType = annotated.getFirst();
        var info = mainType.getAnnotation(CiaExtensionInfo.class);
        var legacy = processingEnv.getElementUtils().getTypeElement(LEGACY);
        var isLegacy = legacy != null && processingEnv.getTypeUtils()
                .isAssignable(mainType.asType(), legacy.asType());
        var provider = isLegacy
                ? LEGACY
                : ExtensionMetadata.PROVIDER;
        var errors = ExtensionMetadata.errors(
                info,
                isLegacy
                        ? 1
                        : 2
        );
        errors.forEach(message -> error(mainType, message));
        var valid = validateMainType(mainType, provider);
        valid &= validateComponentIds(roundEnv, info.namespace());
        if (!valid || !errors.isEmpty()) {
            return true;
        }

        var mainClass = processingEnv.getElementUtils().getBinaryName(mainType).toString();
        var version = processingEnv.getOptions().get(OPTION_EXTENSION_VERSION);
        try {
            writeResource(
                    ExtensionMetadata.DESCRIPTOR,
                    ExtensionMetadata.descriptor(info, mainClass, version)
            );
            writeResource(
                    "META-INF/services/" + provider,
                    mainClass + "\n"
            );
            generated = true;
        } catch (IOException exception) {
            error(mainType, "Failed to generate CIA extension metadata: " + exception.getMessage());
        }

        return true;
    }

    private void error(Element element, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
    }

    private boolean validateMainType(TypeElement mainType, String provider) {
        var valid = true;

        if (mainType.getKind() != ElementKind.CLASS) {
            error(mainType, "@CiaExtensionInfo target must be a class");
            valid = false;
        }
        if (!mainType.getModifiers().contains(Modifier.PUBLIC)) {
            error(mainType, "CIA extension entry point must be public");
            valid = false;
        }
        if (mainType.getModifiers().contains(Modifier.ABSTRACT)) {
            error(mainType, "CIA extension entry point must not be abstract");
            valid = false;
        }
        if (!hasUsableServiceLoaderConstructor(mainType)) {
            error(
                    mainType,
                    "CIA extension entry point must declare a public no-argument constructor"
            );
            valid = false;
        }

        var extensionType = processingEnv.getElementUtils().getTypeElement(provider);
        if (extensionType == null) {
            error(mainType, "Cannot resolve " + provider);
            return false;
        }

        var extensionMirror = extensionType.asType();
        if (!processingEnv.getTypeUtils().isAssignable(mainType.asType(), extensionMirror)) {
            error(mainType, "CIA extension entry point must implement " + provider);
            valid = false;
        }

        return valid;
    }

    private boolean validateComponentIds(RoundEnvironment roundEnv, String namespace) {
        var valid = true;
        var ids = new ComponentIds(namespace);
        for (var element : roundEnv.getElementsAnnotatedWith(CiaJobDef.class)) {
            var job = element.getAnnotation(CiaJobDef.class);
            var errors = ids.errors("job", job.id());
            errors.forEach(message -> error(element, message));
            valid &= errors.isEmpty();
        }
        for (var element : roundEnv.getElementsAnnotatedWith(CiaModeDef.class)) {
            var mode = element.getAnnotation(CiaModeDef.class);
            var errors = ids.errors("mode", mode.id());
            errors.forEach(message -> error(element, message));
            valid &= errors.isEmpty();
        }
        for (var element : roundEnv.getElementsAnnotatedWith(CiaSkillDef.class)) {
            var skill = element.getAnnotation(CiaSkillDef.class);
            var errors = ids.errors("skill", skill.id(), skill.job());
            errors.forEach(message -> error(element, message));
            valid &= errors.isEmpty();
        }
        return valid;
    }

    private void writeResource(String path, String content) throws IOException {
        var filer = processingEnv.getFiler();
        var resource = filer.createResource(StandardLocation.CLASS_OUTPUT, "", path);
        try (var writer = resource.openWriter()) {
            writer.write(content);
        }
    }

    private boolean hasUsableServiceLoaderConstructor(TypeElement mainType) {
        var hasExplicitConstructor = false;
        for (var enclosed : mainType.getEnclosedElements()) {
            if (enclosed.getKind() != ElementKind.CONSTRUCTOR) {
                continue;
            }

            hasExplicitConstructor = true;
            var constructor = (ExecutableElement) enclosed;
            if (constructor.getParameters().isEmpty() && constructor.getModifiers()
                    .contains(Modifier.PUBLIC)) {
                return true;
            }
        }

        return !hasExplicitConstructor;
    }

}
