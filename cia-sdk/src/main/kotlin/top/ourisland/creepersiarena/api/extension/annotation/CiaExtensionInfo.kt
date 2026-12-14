package top.ourisland.creepersiarena.api.extension.annotation

import top.ourisland.creepersiarena.extension.api.Descriptor
import top.ourisland.creepersiarena.extension.api.LoadOrder

/**
 * Mark one ICiaExtension entry point to generate cia-extension.yml and its service entry.
 * A blank version uses the cia.extension.version option. A blank ciaVersion uses that version.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class CiaExtensionInfo(
    val id: String,
    val namespace: String,
    val name: String,
    val version: String = "",
    val apiVersion: Int = Descriptor.CURRENT_API_VERSION,
    val ciaVersion: String = "",
    val authors: Array<String> = [],
    val requiredDependencies: Array<String> = [],
    val optionalDependencies: Array<String> = [],
    val loadOrder: LoadOrder = LoadOrder.NORMAL
)
