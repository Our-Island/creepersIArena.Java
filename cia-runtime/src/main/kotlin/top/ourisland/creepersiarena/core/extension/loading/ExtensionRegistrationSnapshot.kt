package top.ourisland.creepersiarena.core.extension.loading

class ExtensionRegistrationSnapshot(
    jobs: List<String>,
    skills: List<String>,
    modes: List<String>,
    listeners: List<String>,
    installedResources: List<String>,
    mergedYamlResources: List<String>,
    mergedPropertiesResources: List<String>
) {

    @get:JvmName("jobs")
    val jobs: List<String> = java.util.List.copyOf(jobs)

    @get:JvmName("skills")
    val skills: List<String> = java.util.List.copyOf(skills)

    @get:JvmName("modes")
    val modes: List<String> = java.util.List.copyOf(modes)

    @get:JvmName("listeners")
    val listeners: List<String> = java.util.List.copyOf(listeners)

    @get:JvmName("installedResources")
    val installedResources: List<String> = java.util.List.copyOf(installedResources)

    @get:JvmName("mergedYamlResources")
    val mergedYamlResources: List<String> = java.util.List.copyOf(mergedYamlResources)

    @get:JvmName("mergedPropertiesResources")
    val mergedPropertiesResources: List<String> = java.util.List.copyOf(mergedPropertiesResources)

    private fun components() = listOf(
        jobs,
        skills,
        modes,
        listeners,
        installedResources,
        mergedYamlResources,
        mergedPropertiesResources
    )

    override fun equals(other: Any?): Boolean =
        this === other || other is ExtensionRegistrationSnapshot && components() == other.components()

    override fun hashCode(): Int =
        components().fold(0) { hash, field ->
            31 * hash + field.hashCode()
        }

    fun totalComponents() =
        jobs.size + skills.size + modes.size + listeners.size

    fun totalResources() =
        installedResources.size + mergedYamlResources.size + mergedPropertiesResources.size

}
