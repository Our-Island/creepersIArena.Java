package top.ourisland.creepersiarena.core.ability

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.ability.AbilityDecision.*
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.identity.RegisteredComponent
import top.ourisland.creepersiarena.core.player.SessionRoster
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.player.AbilityRule
import top.ourisland.creepersiarena.game.runtime.player.RosterSnapshot
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

class AbilityService(
    private val logger: Logger,
    private val file: Path,
    private val players: SessionRoster?,
    namespaces: NamespaceRegistry,
) : IAbilityRegistry, IAbilityAdmin {

    private val abilities = OwnedRegistry<AbilityId, IAbility>(namespaces)
    private val policies = CopyOnWriteArrayList<RegisteredAbilityPolicy>()
    private val disabled = ConcurrentHashMap.newKeySet<AbilityId>()

    private val reloadLock = ReentrantLock()
    private var candidate: AbilitySettings? = null

    @Volatile
    private var published = AbilitySettings.read(file)

    // Providers can call the public gate synchronously from reload. Other readers keep the old view.
    private val snapshot: AbilitySettings
        get() = if (reloadLock.isHeldByCurrentThread) candidate ?: published else published

    override fun registerAbility(owner: RegistrationOwner, ability: IAbility): Unit =
        registerAbility(owner, *arrayOf(ability))

    override fun registerAbility(owner: RegistrationOwner, vararg providers: IAbility) {
        val entries = providers.map { OwnedRegistry.Registration(it.id, it) }
        abilities.registerAllInitialized(owner, entries) {
            it.reload(config(it.id))
        }
        providers.forEach {
            logger.info("[Ability] Registered {} by {}.", it.id, owner.extensionId())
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
        val removed = abilities.entries().filter { it.owner === owner }
        abilities.clearOwner(owner)
        policies.removeIf { it.owner === owner }
        removed.forEach { disabled.remove(it.id) }
    }

    override fun setAdminEnabled(abilityId: AbilityId, enabled: Boolean) {
        val changed = when {
            enabled -> disabled.remove(abilityId)
            else -> disabled.add(abilityId)
        }
        if (changed) refreshSession()
    }

    private fun refreshSession() {
        val settings = snapshot
        players?.updateAbilities(
            { game -> settings.rules(game) },
            settings.view(CoreAbilities.RESPAWN_COUNTDOWN).disabledRespawn(),
        )
    }

    override fun adminEnabled(abilityId: AbilityId): Boolean =
        abilityId !in disabled

    override fun abilityIds(): List<AbilityId> =
        snapshot.ids(registeredIds())

    private fun registeredIds() =
        abilities.entries().map { it.id }

    override fun config(abilityId: AbilityId): IAbilityConfigView =
        snapshot.view(abilityId)

    fun rules(game: Creation): Map<AbilityId, AbilityRule> =
        snapshot.rules(game)

    fun rules(context: AbilityContext): Map<AbilityId, AbilityRule> =
        snapshot.rules(context)

    private fun AbilitySettings.rules(game: Creation) = this.rules(
        AbilityContext.builder().modeId(game.mode).arenaId(game.arena).build()
    )

    private fun AbilitySettings.rules(context: AbilityContext): Map<AbilityId, AbilityRule> =
        ids(registeredIds()).associateWith { rule(it, context, adminEnabled(it)) }

    override fun isEnabled(id: AbilityId?, context: AbilityContext?): Boolean {
        if (id == null) return false
        var state = snapshot.rule(
            id,
            context,
            adminEnabled(id)
        ).at(context?.phase)
        if (state == DENY) return false
        val session = players?.active
        val roster = session?.snapshot() as? RosterSnapshot<*>
        if (roster != null) {
            val member = context?.player?.let { roster.member(it.uniqueId) }
            state = state.combine(evaluate(id, "mode", "mode policy") {
                roster.ability(member, id)
            })
            if (state == DENY) return false
        }
        policies.forEach { entry ->
            val owner = entry.owner.extensionId().value
            state = state.combine(evaluate(id, owner, "policy") {
                entry.value.evaluate(id, context)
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
    ): AbilityDecision =
        try {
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

    fun checkpoint(): () -> Unit {
        val previous = published
        return {
            if (published !== previous) applySettings(previous)
        }
    }

    override fun reload() {
        reloadProviders()
        refreshSession()
    }

    fun reloadProviders(): Unit = applySettings(AbilitySettings.read(file))

    private fun applySettings(next: AbilitySettings) = reloadLock.withLock {
        check(reloadLock.holdCount == 1) { "Recursive ability reload" }
        players?.active?.let {
            next.rules(it.context)
            next.view(CoreAbilities.RESPAWN_COUNTDOWN).disabledRespawn()
        }

        val updated = ArrayDeque<IAbility>()
        candidate = next
        try {
            for (entry in abilities.entries()) {
                val provider = entry.value
                updated.addFirst(provider)
                provider.reload(next.view(provider.id))
            }
            published = next
        } catch (failure: Throwable) {
            candidate = null
            updated.forEach {
                try {
                    it.reload(published.view(it.id))
                } catch (rollback: Throwable) {
                    if (rollback !== failure) failure.addSuppressed(rollback)
                }
            }
            throw failure
        } finally {
            candidate = null
        }
    }

    fun registeredAbilities(): List<RegisteredAbility> =
        java.util.List.copyOf(abilities.entries().map { it.registration() })

    fun registeredPolicies(): List<RegisteredAbilityPolicy> =
        java.util.List.copyOf(policies)

    fun registeredAbility(id: AbilityId): RegisteredAbility? =
        abilities[id]?.registration()

    private fun RegisteredComponent<AbilityId, IAbility>.registration() =
        RegisteredAbility(owner, id, value)

}

data class RegisteredAbility(
    val owner: RegistrationOwner,
    val id: AbilityId,
    val value: IAbility,
)

data class RegisteredAbilityPolicy(
    val owner: RegistrationOwner,
    val value: IAbilityPolicy
)
