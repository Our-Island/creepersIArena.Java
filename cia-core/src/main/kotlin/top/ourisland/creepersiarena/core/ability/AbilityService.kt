package top.ourisland.creepersiarena.core.ability

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.ability.AbilityDecision.*
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths
import top.ourisland.creepersiarena.api.identity.CiaNamespace
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.config.model.detached
import top.ourisland.creepersiarena.core.game.ModeView
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.identity.RegisteredComponent
import top.ourisland.creepersiarena.paper.adapter.BukkitAbilityConfigView
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Supplier

class AbilityService(
    private val logger: Logger,
    private val file: Path,
    private val modeView: Supplier<ModeView?>,
    namespaces: NamespaceRegistry,
) : IAbilityRegistry, IAbilityAdmin {

    private val abilities = OwnedRegistry<AbilityId, IAbility>(namespaces)
    private val policies = CopyOnWriteArrayList<RegisteredAbilityPolicy>()
    private val disabled = ConcurrentHashMap.newKeySet<AbilityId>()

    @Volatile
    private var snapshot = YamlConfiguration.loadConfiguration(file.toFile())

    override fun registerAbility(owner: RegistrationOwner, ability: IAbility) =
        registerAbility(owner, *arrayOf(ability))

    override fun registerAbility(owner: RegistrationOwner, vararg providers: IAbility) {
        val entries = providers
                .map { OwnedRegistry.Registration(it.id(), it) }
        abilities.registerAllInitialized(owner, entries) { it.reload(config(it.id())) }
        providers.forEach {
            logger.info("[Ability] Registered {} by {}.", it.id(), owner.extensionId())
        }
    }

    override fun registerPolicy(owner: RegistrationOwner, policy: IAbilityPolicy) {
        policies.add(RegisteredAbilityPolicy(owner, policy))
        logger.info(
            "[Ability] Registered policy {} by {}.",
            policy.javaClass.simpleName,
            owner.extensionId(),
        )
    }

    fun clearOwner(owner: RegistrationOwner) {
        val removed = abilities.entries().filter { it.owner() === owner }
        abilities.clearOwner(owner)
        policies.removeIf { it.owner() === owner }
        removed.forEach { disabled.remove(it.id()) }
    }

    override fun setAdminEnabled(abilityId: AbilityId, enabled: Boolean) {
        if (enabled)
            disabled.remove(abilityId)
        else
            disabled.add(abilityId)
    }

    override fun adminEnabled(abilityId: AbilityId) =
        abilityId !in disabled

    override fun abilityIds(): List<AbilityId> {
        val ids = abilities.entries()
                .mapTo(mutableSetOf()) { it.id() }
        val root = StrictConfig.section(
            snapshot,
            "game.abilities",
            "game.abilities"
        )
        root?.getKeys(false)
                ?.forEach {
                    val path = "game.abilities.$it"
                    val section = requireNotNull(
                        StrictConfig.section(
                            root,
                            it,
                            path
                        )
                    ) {
                        "Missing ability namespace section $path"
                    }
                    val namespace = try {
                        CiaNamespace.parse(it)
                    } catch (failure: IllegalArgumentException) {
                        throw IllegalArgumentException(
                            "Invalid ability namespace at $path",
                            failure
                        )
                    }
                    collectIds(namespace, section, "", ids)
                }
        return java.util.List.copyOf(ids.sortedBy { it.asString() })
    }

    private fun collectIds(
        namespace: CiaNamespace,
        section: ConfigurationSection,
        path: String,
        ids: MutableSet<AbilityId>,
    ) {
        if (path.isNotEmpty() && section.isAbility()) {
            try {
                ids.add(AbilityId.of(namespace, path))
            } catch (failure: IllegalArgumentException) {
                throw IllegalArgumentException(
                    "Invalid ability configuration path ${section.currentPath}",
                    failure,
                )
            }
            return
        }
        section.getKeys(false).forEach {
            val fullPath = "${section.currentPath}.$it"
            val child = requireNotNull(StrictConfig.section(section, it, fullPath)) {
                "Missing ability section at $fullPath"
            }
            collectIds(
                namespace,
                child,
                if (path.isEmpty()) it else "$path/$it",
                ids
            )
        }
    }

    private fun ConfigurationSection.isAbility() =
        contains("enabled")
                || contains("default-active")
                || isConfigurationSection("settings")

    private fun section(id: AbilityId): ConfigurationSection? {
        val path = "game.abilities.${CiaConfigPaths.section(id)}"
        return StrictConfig.section(snapshot, path, path)
    }

    override fun config(abilityId: AbilityId): IAbilityConfigView =
        BukkitAbilityConfigView(abilityId, section(abilityId)?.detached())

    fun configured(id: AbilityId?, context: AbilityContext?): AbilityDecision {
        if (id == null) return DENY
        val section = section(id) ?: return DENY
        val view = BukkitAbilityConfigView(id, section)
        if (!view.enabled(false) || !adminEnabled(id)) return DENY
        var state = if (view.defaultActive(false)) ALLOW else PASS

        if (context == null) return state
        context.modeId()?.let {
            state = section.overrideAt(
                "modes.${CiaConfigPaths.section(it)}",
                context.phase(),
                state
            )
        }

        if (state == DENY) return DENY
        context.arenaId()?.let {
            state = section.overrideAt(
                "arenas.${it.value()}",
                context.phase(),
                state
            )
        }

        return state
    }

    private fun ConfigurationSection.overrideAt(
        key: String,
        phase: String?,
        previous: AbilityDecision,
    ): AbilityDecision {
        val path = "$currentPath.$key"
        val rule = StrictConfig.section(this, key, path) ?: return previous
        val enabled = if (rule.contains("enabled")) {
            StrictConfig.bool(
                rule,
                "enabled",
                false,
                "$path.enabled"
            )
        } else null
        if (enabled == false)
            return DENY
        val phases = StrictConfig.stringList(
            rule,
            "phases",
            emptyList(),
            "$path.phases"
        )
        if (phases.isNotEmpty() && phase !in phases) return DENY
        return if (enabled == true)
            ALLOW
        else
            previous
    }

    override fun isEnabled(id: AbilityId?, context: AbilityContext?): Boolean {
        var state = configured(id, context)
        if (state == DENY || id == null) return false
        val manager = modeView.get()
        if (manager != null) {
            for (policy in manager.modePolicies()) {
                state = state.combine(evaluate(id, "mode", "mode policy") {
                    policy.evaluateAbility(id, context)
                })
                if (state == DENY) return false
            }
        }
        policies.forEach { entry ->
            val owner = entry.owner().extensionId().value()
            state = state.combine(evaluate(id, owner, "policy") {
                entry.value().evaluate(id, context)
            })
            if (state == DENY) return false
        }
        return state == ALLOW
    }

    private inline fun evaluate(
        id: AbilityId,
        owner: String,
        kind: String,
        block: () -> AbilityDecision?,
    ): AbilityDecision = try {
        block() ?: PASS
    } catch (failure: Throwable) {
        logger.warn(
            "[Ability] $kind failed owner={} ability={} err={}",
            owner,
            id,
            failure.message,
            failure,
        )
        DENY
    }

    override fun reload() {
        snapshot = YamlConfiguration.loadConfiguration(file.toFile())
        abilities.entries().forEach {
            it.value().reload(config(it.id()))
        }
    }

    fun registeredAbilities(): List<RegisteredAbility> =
        java.util.List.copyOf(abilities.entries().map { it.registration() })

    fun registeredPolicies(): List<RegisteredAbilityPolicy> =
        java.util.List.copyOf(policies)

    fun registeredAbility(id: AbilityId): RegisteredAbility? =
        abilities.get(id)?.registration()

    private fun RegisteredComponent<AbilityId, IAbility>.registration() =
        RegisteredAbility(owner(), id(), value())

}
