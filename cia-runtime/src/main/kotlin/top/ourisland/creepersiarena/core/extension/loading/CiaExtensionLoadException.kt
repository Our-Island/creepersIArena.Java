package top.ourisland.creepersiarena.core.extension.loading

class CiaExtensionLoadException @JvmOverloads constructor(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
