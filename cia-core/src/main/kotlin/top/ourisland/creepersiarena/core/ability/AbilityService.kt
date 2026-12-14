package top.ourisland.creepersiarena.core.ability

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.ability.AbilityDecision.*
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.identity.CiaConfigPaths
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.config.model.detached
import top.ourisland.creepersiarena.core.config.readYaml
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.core.game.disabledRespawn
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.identity.RegisteredComponent
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.game.api.player.AbilityRule
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import top.ourisland.creepersiarena.paper.adapter.BukkitAbilityConfigView
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Supplier

class AbilityService(
    private val logger: Logger,
    private val file: Path,
    private val players: Supplier<SessionRoster?>,
    namespaces: NamespaceRegistry,
) : IAbilityRegistry, IAbilityAdmin {

    private val abilities = OwnedRegistry<AbilityId, IAbility>(namespaces)
    private val policies = CopyOnWriteArrayList<RegisteredAbilityPolicy>()
    private val disabled = ConcurrentHashMap.newKeySet<AbilityId>()

    @Volatile
    private var published = file.readYaml()

    private val loading = ThreadLocal<YamlConfiguration>()
    private val snapshot get() = loading.get() ?: published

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
        val changed = when {
            enabled -> disabled.remove(abilityId)
            else -> disabled.add(abilityId)
        }
        if (changed) refreshSession()
    }

    private fun refreshSession() {
        players.get()?.updateAbilities(
            ::rules,
            config(CoreAbilities.RESPAWN_COUNTDOWN).disabledRespawn(),
        )
    }

    fun rules(game: Creation): Map<AbilityId, AbilityRule> {
        val context = AbilityContext.builder()
                .modeId(game.mode)
                .arenaId(game.arena)
                .build()
        return rules(context)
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
                        Namespace(it)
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
        namespace: Namespace,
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

    fun rules(context: AbilityContext): Map<AbilityId, AbilityRule> =
        abilityIds().associateWith { rule(it, context) }

    private fun rule(id: AbilityId, context: AbilityContext?): AbilityRule {
        val section = section(id) ?: return AbilityRule(DENY)
        val view = BukkitAbilityConfigView(id, section)
        if (!view.enabled(false) || !adminEnabled(id))
            return AbilityRule(DENY)
        var decision = when {
            view.defaultActive(false) -> ALLOW
            else -> PASS
        }
        var allowed: Set<String>? = null
        val paths = listOfNotNull(
            context?.modeId()?.let { "modes.${CiaConfigPaths.section(it)}" },
            context?.arenaId()?.let { "arenas.${it.value}" },
        )
        paths.forEach {
            val path = "${section.currentPath}.$it"
            val override = StrictConfig.section(
                section,
                it,
                path
            ) ?: return@forEach
            if (override.contains("enabled")) {
                if (!StrictConfig.bool(
                        override,
                        "enabled",
                        false,
                        "$path.enabled"
                    )
                )
                    return AbilityRule(DENY)
                decision = ALLOW
            }
            val phases = StrictConfig.stringList(
                override,
                "phases",
                emptyList(),
                "$path.phases"
            )
            if (phases.isNotEmpty()) allowed = allowed?.intersect(phases) ?: phases.toSet()
        }
        return AbilityRule(decision, allowed)
    }

    override fun isEnabled(id: AbilityId?, context: AbilityContext?): Boolean {
        if (id == null) return false
        var state = rule(id, context).at(context?.phase())
        if (state == DENY) return false
        val session = players.get()?.active()
        val roster = session?.snapshot() as? RosterSnapshot<*>
        if (roster != null) {
            val member = context?.player()?.let { roster.member(it.uniqueId) }
            state = state.combine(evaluate(id, "mode", "mode policy") {
                roster.ability(member, id)
            })
            if (state == DENY) return false
        }
        policies.forEach { entry ->
            val owner = entry.owner().extensionId().value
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

    fun checkpoint(): Runnable {
        val previous = published
        return Runnable {
            if (published !== previous) applySettings(previous)
        }
    }

    override fun reload() {
        reloadProviders()
        refreshSession()
    }

    fun reloadProviders() = applySettings(file.readYaml())

    @Synchronized
    private fun applySettings(candidate: YamlConfiguration) {
        check(loading.get() == null) { "Recursive ability reload" }
        val providers = abilities.entries().map { it.value() }
        val updated = ArrayDeque<IAbility>()
        loading.set(candidate)
        try {
            players.get()?.active()?.let { session ->
                rules(session.context)
                config(CoreAbilities.RESPAWN_COUNTDOWN).disabledRespawn()
            }
            for (provider in providers) {
                updated.addFirst(provider)
                provider.reload(config(provider.id()))
            }
            published = candidate
        } catch (failure: Throwable) {
            loading.set(published)
            for (provider in updated) {
                try {
                    provider.reload(config(provider.id()))
                } catch (rollback: Throwable) {
                    if (rollback !== failure) failure.addSuppressed(rollback)
                }
            }
            throw failure
        } finally {
            loading.remove()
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
