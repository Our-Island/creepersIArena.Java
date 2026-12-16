package top.ourisland.creepersiarena.core.extension.loading

import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.core.database.DatabaseMigrationRegistry
import top.ourisland.creepersiarena.core.extension.discovery.AnnotationComponentScanner
import top.ourisland.creepersiarena.core.extension.discovery.ComponentCatalog
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.extension.runtime.ExtensionHost
import top.ourisland.creepersiarena.extension.runtime.ExtensionSource
import top.ourisland.creepersiarena.paper.adapter.PaperEventBridge
import top.ourisland.creepersiarena.paper.api.PaperContent
import top.ourisland.creepersiarena.paper.api.PaperContent.Installation
import java.time.Instant

internal class PaperExtensions(
    private val plugin: Plugin,
    private val catalog: ComponentCatalog,
    private val migrations: DatabaseMigrationRegistry,
    private val initial: Map<Class<*>, Any>,
    private val configure: () -> PublishedContent,
) : ExtensionHost {

    private var content: PublishedContent? = null
    private val entries = linkedMapOf<ExtensionId, PaperRegistration>()

    val registrations
        get() = entries.values.toList()

    override fun bind(
        source: ExtensionSource,
        context: ExtensionContext
    ): (Class<*>) -> Any? {
        val registration = PaperRegistration(plugin, catalog, source, context)
        val owner = context.owner()
        entries[owner] = registration
        context.own { entries.remove(owner) }
        val token = registration.owner()
        context.own { migrations.clearOwner(token) }
        context.own { content?.clearOwner(token) }
        context.own { catalog.clearOwner(token) }
        return {
            when (it) {
                PaperContent::class.java -> registration
                else -> initial[it] ?: content?.services?.get(it)
            }
        }
    }

    override fun prepare(definitions: Map<ExtensionId, ExtensionDefinition>) {
        entries.forEach { (id, entry) -> entry.validate(definitions.getValue(id)) }
        entries.values.forEach { it.install() }
        content = configure()
    }

    fun registerListeners() =
        entries.values.forEach { it.registerListeners() }

}

internal class PaperRegistration(
    private val plugin: Plugin,
    private val catalog: ComponentCatalog,
    val source: ExtensionSource,
    val context: ExtensionContext,
) : PaperContent {

    private data class Request(
        val source: String,
        val target: String,
        val mode: Installation
    )

    val loadedAt: Instant = Instant.now()
    private val files = ContentResources(
        plugin,
        source.descriptor,
        source.loader,
        plugin.dataFolder.toPath(),
    )
    private val requests = linkedSetOf<Request>()
    private val packages = linkedSetOf<String>()
    private val listeners = mutableListOf<Listener>()
    lateinit var inventory: ProviderInventory
        private set
    private var published = false

    override fun owner() =
        source.owner

    override fun plugin() =
        plugin

    override fun resource(
        source: String,
        target: String,
        installation: Installation
    ) {
        check(!::inventory.isInitialized)
        requests += Request(source, target, installation)
    }

    override fun components(packageName: String) {
        check(!::inventory.isInitialized)
        packages += packageName
    }

    override fun listen(vararg listeners: Listener) {
        check(!published)
        listeners.forEach { listener ->
            context.own {
                if (published) PaperEventBridge.unregister(listener)
            }
            this.listeners += listener
        }
    }

    fun validate(definition: ExtensionDefinition) {
        for ((path, target) in requests) {
            files.resolvePluginDataTarget(target)
            require(path in definition.resources) { "Undeclared resource $path" }
        }
        val components = ComponentCatalog(NamespaceRegistry().apply { claim(owner()) })
        val scanner = AnnotationComponentScanner()
        packages.forEach {
            scanner.scanInto(
                source.loader,
                source.jar,
                it,
                components,
                owner()
            )
        }
        inventory = ProviderInventory(components.jobs(), components.skills(), definition)
        catalog.validateComponents(owner(), inventory.jobs, inventory.skills)
    }

    fun install() {
        requests.forEach { (path, target, mode) ->
            when (mode) {
                Installation.COPY_IF_MISSING -> files.installResource(path, target)
                Installation.MERGE_YAML -> files.mergeYamlResource(path, target)
                Installation.MERGE_PROPERTIES -> files.mergePropertiesResource(path, target)
            }
        }
        catalog.registerComponents(owner(), inventory.jobs, inventory.skills)
    }

    fun registerListeners() {
        check(!published)
        published = true
        listeners.forEach { PaperEventBridge.register(plugin(), it) }
    }

    fun snapshot(): ExtensionRegistrationSnapshot {
        val resources = files.snapshot()
        return ExtensionRegistrationSnapshot(
            inventory.paperJobs + inventory.portableJobs,
            inventory.paperSkills + inventory.portableSkills,
            inventory.portable.modes.map { it.id().asString() },
            listeners.map { it.javaClass.name },
            resources.installedResources,
            resources.mergedYamlResources,
            resources.mergedPropertiesResources,
        )
    }

}

internal class PublishedContent(
    val services: Map<Class<*>, Any>,
    private val removals: List<(RegistrationOwner) -> Unit>,
) {

    fun clearOwner(owner: RegistrationOwner) {
        var failure: Throwable? = null
        removals.forEach {
            try {
                it(owner)
            } catch (error: Throwable) {
                if (failure == null) failure = error
            }
        }
        failure?.let { throw it }
    }

}

internal class ProviderInventory(
    val jobs: List<IJob>,
    val skills: List<ISkillDefinition>,
    val portable: ExtensionDefinition,
) {

    val paperJobs = jobs.map { it.id().asString() }
    val paperSkills = skills.map { it.id().asString() }
    val portableJobs = portable.jobs.map { it.id.asString() }
    val portableSkills = portable.skills.map { it.id.asString() }
    val sharedJobs = paperJobs.intersect(portableJobs.toSet())
    val sharedSkills = paperSkills.intersect(portableSkills.toSet())

}
