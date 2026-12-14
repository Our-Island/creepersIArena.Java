package top.ourisland.creepersiarena.core.extension.loading

import org.bukkit.event.Listener
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.bootstrap.discovery.AnnotationComponentScanner
import top.ourisland.creepersiarena.core.bootstrap.discovery.ComponentCatalog
import top.ourisland.creepersiarena.core.database.DatabaseMigrationRegistry
import top.ourisland.creepersiarena.core.economy.CurrencyRegistry
import top.ourisland.creepersiarena.core.economy.cosmetic.CosmeticRegistry
import top.ourisland.creepersiarena.core.economy.store.StoreRegistry
import top.ourisland.creepersiarena.core.game.death.DeathResolutionRegistry
import top.ourisland.creepersiarena.core.game.mutation.MutationRegistry
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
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
    private val rt: BootstrapRuntime,
    private val catalog: ComponentCatalog,
    private val installModules: () -> Unit,
) : ExtensionHost {

    private val entries = linkedMapOf<ExtensionId, PaperRegistration>()

    val registrations get() = entries.values.toList()

    override fun bind(source: ExtensionSource, context: ExtensionContext): (Class<*>) -> Any? {
        val registration = PaperRegistration(rt, catalog, source, context)
        val owner = context.owner()
        entries[owner] = registration
        context.own { entries.remove(owner) }
        val token = registration.owner()
        context.own { rt.getService(DatabaseMigrationRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(DeathResolutionRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(MutationRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(StoreRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(CosmeticRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(CurrencyRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(AbilityService::class.java)?.clearOwner(token) }
        context.own { rt.getService(SkillRegistry::class.java)?.clearOwner(token) }
        context.own { rt.getService(JobManager::class.java)?.clearOwner(token) }
        context.own { catalog.clearOwner(token) }
        return { type ->
            when (type) {
                PaperContent::class.java -> registration
                else -> if (type.isContract()) rt.getService(type) else null
            }
        }
    }

    private fun Class<*>.isContract(): Boolean =
        packageName.startsWith("top.ourisland.creepersiarena.api.") ||
                packageName == "top.ourisland.creepersiarena.paper.api"

    override fun prepare(definitions: Map<ExtensionId, ExtensionDefinition>) {
        entries.forEach { (id, entry) -> entry.validate(definitions.getValue(id)) }
        entries.values.forEach { it.install() }
        installModules()
    }

    fun registerListeners() = entries.values.forEach { it.registerListeners() }

}

internal class PaperRegistration(
    private val rt: BootstrapRuntime,
    private val catalog: ComponentCatalog,
    val source: ExtensionSource,
    val context: ExtensionContext,
) : PaperContent {

    private data class Request(val source: String, val target: String, val mode: Installation)

    val loadedAt: Instant = Instant.now()
    private val files = ContentResources(
        rt,
        source.descriptor,
        source.loader,
        rt.plugin.dataFolder.toPath(),
    )
    private val requests = linkedSetOf<Request>()
    private val packages = linkedSetOf<String>()
    private val listeners = mutableListOf<Listener>()
    private val components = ComponentCatalog(NamespaceRegistry().apply { claim(source.owner) })
    private lateinit var definition: ExtensionDefinition
    private var published = false

    override fun owner() = source.owner

    override fun plugin() = rt.plugin

    override fun resource(source: String, target: String, installation: Installation) {
        check(!::definition.isInitialized)
        requests += Request(source, target, installation)
    }

    override fun components(packageName: String) {
        check(!::definition.isInitialized)
        packages += packageName
    }

    override fun listen(vararg listeners: Listener) {
        check(!published)
        for (listener in listeners) {
            context.own {
                if (published) PaperEventBridge.unregister(listener)
            }
            this.listeners += listener
        }
    }

    fun validate(definition: ExtensionDefinition) {
        this.definition = definition
        for (request in requests) {
            require(request.source in definition.resources) { "Undeclared resource ${request.source}" }
        }
        val scanner = AnnotationComponentScanner()
        for (name in packages) {
            scanner.scanInto(source.loader, source.jar, name, components, owner())
        }
        catalog.validateComponents(
            owner(),
            components.jobs(),
            components.skills(),
        )
    }

    fun install() {
        for ((path, target, mode) in requests) {
            when (mode) {
                Installation.COPY_IF_MISSING -> files.installResource(path, target)
                Installation.MERGE_YAML -> files.mergeYamlResource(path, target)
                Installation.MERGE_PROPERTIES -> files.mergePropertiesResource(path, target)
            }
        }
        catalog.registerComponents(
            owner(),
            components.jobs(),
            components.skills(),
        )
    }

    fun registerListeners() {
        check(!published)
        published = true
        listeners.forEach { PaperEventBridge.register(plugin(), it) }
    }

    fun snapshot(): ExtensionRegistrationSnapshot {
        val resources = files.snapshot()
        return ExtensionRegistrationSnapshot(
            components.jobs().map { it.id().asString() } +
                    definition.jobs.map { it.id.asString() },
            components.skills().map { it.id().asString() } +
                    definition.skills.map { it.id.asString() },
            definition.modes.map { it.id().asString() },
            listeners.map { it.javaClass.name },
            resources.installedResources,
            resources.mergedYamlResources,
            resources.mergedPropertiesResources,
        )
    }

}
