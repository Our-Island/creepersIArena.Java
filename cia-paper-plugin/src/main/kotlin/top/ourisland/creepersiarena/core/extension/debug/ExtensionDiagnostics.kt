package top.ourisland.creepersiarena.core.extension.debug

import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.core.extension.discovery.ComponentCatalog
import top.ourisland.creepersiarena.core.extension.loading.PaperExtensions
import top.ourisland.creepersiarena.core.extension.loading.PaperRegistration
import top.ourisland.creepersiarena.core.identity.RegisteredComponent
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.runtime.ExtensionRuntime
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.format.DateTimeFormatter

internal class ExtensionDiagnostics(
    private val plugin: Plugin,
    private val manager: PaperExtensions,
    private val catalog: ComponentCatalog,
    private val jobs: JobManager,
    private val skills: SkillRegistry,
    private val runtime: ExtensionRuntime,
) {

    fun infoLines(rawId: String): List<String> {
        val id = try {
            ExtensionId(rawId)
        } catch (exception: IllegalArgumentException) {
            return listOf(exception.message ?: "Invalid extension id: $rawId")
        }

        val loaded = manager.registrations.find { it.source.descriptor.id == id }
        if (loaded != null) return loadedInfoLines(loaded)

        return listOf("CIA extension not found: ${id.value}")
    }

    private fun loadedInfoLines(
        loaded: PaperRegistration
    ): List<String> {
        val descriptor = loaded.source.descriptor
        val snapshot = loaded.snapshot()
        val lines = ArrayList<String>()

        lines.add("id=${descriptor.id.value}")
        lines.add("namespace=${descriptor.namespace.value}")
        lines.add("status=ENABLED")
        lines.add("name=${descriptor.name}")
        lines.add("version=${descriptor.version}")
        lines.add("main=${descriptor.mainClass}")
        lines.add("api-version=${descriptor.apiVersion}")
        lines.add("cia-version=${descriptor.ciaVersion}")
        lines.add("load-order=${descriptor.order}")
        lines.add("authors=${descriptor.authors}")
        lines.add("required-dependencies=${descriptor.required}")
        lines.add("optional-dependencies=${descriptor.optional}")
        lines.add("jar=${loaded.source.jar}")
        lines.add("data-folder=${loaded.context.dataFolder()}")
        lines.add("loaded-at=${loaded.loadedAt}")

        appendList(lines, "registered-jobs", snapshot.jobs)
        appendList(lines, "registered-skills", snapshot.skills)
        with(loaded.inventory) {
            appendList(lines, "paper.jobs", paperJobs)
            appendList(lines, "paper.skills", paperSkills)
            appendList(lines, "portable.jobs", portableJobs)
            appendList(lines, "portable.commands", portableSkills)
            if (sharedJobs.isNotEmpty()) appendList(lines, "shared.job-ids", sharedJobs.toList())
            if (sharedSkills.isNotEmpty()) appendList(
                lines,
                "shared.skill-ids",
                sharedSkills.toList()
            )
        }
        appendList(lines, "registered-modes", snapshot.modes)
        appendList(lines, "registered-listeners", snapshot.listeners)
        appendList(lines, "installed-resources", snapshot.installedResources)
        appendList(lines, "merged-yaml-resources", snapshot.mergedYamlResources)
        appendList(lines, "merged-properties-resources", snapshot.mergedPropertiesResources)

        appendOwnerRuntimeView(descriptor.id, lines)
        return lines
    }

    private fun appendList(
        lines: MutableList<String>,
        label: String,
        values: List<String>
    ) {
        lines.add("$label=${sorted(values)}")
    }

    private fun appendOwnerRuntimeView(
        extensionId: ExtensionId,
        lines: MutableList<String>
    ) {
        appendList(
            lines,
            "catalog-jobs",
            ownedIds(catalog.registeredJobs(), extensionId) { it.toString() })
        appendList(
            lines,
            "catalog-skills",
            ownedIds(catalog.registeredSkills(), extensionId) { it.toString() })
        appendList(
            lines,
            "catalog-modes",
            runtime.definition(extensionId)
                    ?.modes.orEmpty().map { it.id().asString() },
        )
    }

    private fun sorted(values: List<String>): List<String> =
        values.sorted()

    private fun <K : Any, T : Any> ownedIds(
        components: Collection<RegisteredComponent<K, T>>,
        extensionId: ExtensionId,
        keyFn: (K) -> String
    ): List<String> =
        components
                .asSequence()
                .filter { it.owner.extensionId() == extensionId }
                .map { keyFn(it.id) }
                .sorted()
                .toList()

    fun writeDump(): Path {
        val target = plugin
                .dataFolder
                .toPath()
                .resolve("extension-cache/extensions-dump.txt")

        try {
            Files.createDirectories(target.parent)
            Files.writeString(
                target,
                dumpLines().joinToString(System.lineSeparator()) + System.lineSeparator(),
                StandardCharsets.UTF_8
            )
            return target
        } catch (ex: IOException) {
            throw IllegalStateException("Failed to write extension dump: $target", ex)
        }
    }

    fun dumpLines(): List<String> {
        val lines = ArrayList<String>()

        lines.add("# CreepersIArena extension dump")
        lines.add("generated-at=${DateTimeFormatter.ISO_INSTANT.format(Instant.now())}")
        lines.add("plugin=${plugin.name} version=${plugin.pluginMeta.version}")
        lines.add("")
        lines.add("## Extensions")
        lines.addAll(listLines())
        lines.add("")

        manager.registrations
                .sortedBy {
                    it.source.descriptor.id.value
                }
                .forEach {
                    lines.add("## Extension ${it.source.descriptor.id.value}")
                    lines.addAll(loadedInfoLines(it))
                    lines.add("")
                }

        lines.add("## Runtime registry owners")
        appendRuntimeOwners(lines)

        return lines
    }

    fun listLines(): List<String> {
        val lines = ArrayList<String>()

        lines.add(
            "CIA extensions: loaded=${manager.registrations.size} failed=0"
        )

        manager.registrations
                .sortedBy { it.source.descriptor.id.value }
                .forEach {
                    val descriptor = it.source.descriptor
                    val snapshot = it.snapshot()

                    lines.add(
                        "- ${descriptor.id.value}" +
                                " namespace=${descriptor.namespace.value}" +
                                " [ENABLED]" +
                                " version=${descriptor.version}" +
                                " jobs=${snapshot.jobs.size}" +
                                " skills=${snapshot.skills.size}" +
                                " modes=${snapshot.modes.size}" +
                                " listeners=${snapshot.listeners.size}" +
                                " resources=${snapshot.totalResources()}"
                    )
                }

        if (manager.registrations.isEmpty()) {
            lines.add("No CIA extensions have been discovered.")
        }

        return lines
    }

    private fun appendRuntimeOwners(
        lines: MutableList<String>
    ) {
        appendGrouped(lines, "catalog.jobs", catalog.registeredJobs()) { it.toString() }
        appendGrouped(lines, "catalog.skills", catalog.registeredSkills()) { it.toString() }
        appendGrouped(lines, "runtime.jobs", jobs.registeredJobs()) { it.toString() }
        appendGrouped(lines, "runtime.skills", skills.registeredSkills()) { it.toString() }
        appendList(lines, "runtime.modes", sorted(runtime.playerModes.map { it.asString() }))
    }

    private fun <K : Any, T : Any> appendGrouped(
        lines: MutableList<String>,
        title: String,
        components: Collection<RegisteredComponent<K, T>>,
        keyFn: (K) -> String
    ) {
        lines.add("$title:")

        val grouped = LinkedHashMap<String, MutableList<String>>()

        components.forEach { (owner, id) ->
            grouped
                    .getOrPut(owner.extensionId().value) { ArrayList() }
                    .add(keyFn(id))
        }

        if (grouped.isEmpty()) {
            lines.add("  <empty>")
            return
        }

        grouped.entries
                .sortedBy { it.key }
                .forEach { lines.add("  ${it.key} -> ${sorted(it.value)}") }
    }

}
