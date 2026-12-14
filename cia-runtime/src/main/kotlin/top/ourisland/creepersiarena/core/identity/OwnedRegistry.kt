package top.ourisland.creepersiarena.core.identity

import top.ourisland.creepersiarena.api.identity.CiaResourceId
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import java.util.function.Consumer

class OwnedRegistry<K : CiaResourceId, V : Any>(private val namespaces: NamespaceRegistry) {

    @JvmRecord
    data class Registration<K : Any, V : Any>(
        val id: K,
        val value: V
    )

    private val entries = linkedMapOf<K, RegisteredComponent<K, V>>()
    private var initializing: Set<K> = emptySet()

    fun register(owner: RegistrationOwner, id: K, value: V) =
        registerInitialized(owner, id, value) {}

    fun registerInitialized(
        owner: RegistrationOwner,
        id: K,
        value: V,
        initializer: Consumer<in V>
    ) =
        registerAllInitialized(
            owner,
            listOf(Registration(id, value)),
            initializer
        )

    fun registerAll(
        owner: RegistrationOwner,
        registrations: Collection<Registration<K, V>>
    ) =
        registerAllInitialized(owner, registrations) { }

    @Synchronized
    fun registerAllInitialized(
        owner: RegistrationOwner,
        registrations: Collection<Registration<K, V>>,
        initializer: Consumer<in V>
    ) {
        requireIdle("start another registration batch")
        val proposed = validate(owner, registrations)
        initializing = proposed.keys
        try {
            proposed.values.forEach { initializer.accept(it.value) }
            entries.putAll(proposed)
        } finally {
            initializing = emptySet()
        }
    }

    @Synchronized
    fun validateAll(
        owner: RegistrationOwner,
        registrations: Collection<Registration<K, V>>
    ) {
        requireIdle("validate another registration batch")
        validate(owner, registrations)
    }

    @Synchronized
    fun replaceOwner(
        owner: RegistrationOwner,
        replacements: Collection<Registration<K, V>>
    ) {
        requireIdle("replace an owner snapshot")
        val proposed = validate(
            owner,
            replacements,
            replacing = true
        )
        entries.values.removeIf { it.owner === owner }
        entries.putAll(proposed)
    }

    @Synchronized
    fun replaceAllValidated(replacements: Collection<RegisteredComponent<K, V>>) {
        requireIdle("replace the registry snapshot")
        val proposed = validateBatch(replacements) { null }
        entries.clear()
        entries.putAll(proposed)
    }

    private fun validate(
        owner: RegistrationOwner,
        registrations: Collection<Registration<K, V>>,
        replacing: Boolean = false
    ) =
        validateBatch(
            registrations.map { RegisteredComponent(owner, it.id, it.value) }
        ) { id ->
            entries[id]?.takeUnless { replacing && it.owner === owner }
        }

    private fun validateBatch(
        candidates: Collection<RegisteredComponent<K, V>>,
        conflict: (K) -> RegisteredComponent<K, V>?
    ): Map<K, RegisteredComponent<K, V>> {
        val proposed = linkedMapOf<K, RegisteredComponent<K, V>>()
        candidates.forEach {
            val (owner, id, value) = it
            namespaces.requireOwnership(owner, id.namespace())
            val existing = proposed.putIfAbsent(id, it)
                ?: conflict(id)
                ?: return@forEach
            throw DuplicateRegistrationException(
                id.asString(),
                existing.owner,
                existing.value,
                owner,
                value
            )
        }
        return proposed
    }

    private fun requireIdle(operation: String) {
        check(initializing.isEmpty()) {
            "Cannot $operation while registrations are being initialized: ${initializing.map { it.asString() }}"
        }
    }

    @Synchronized
    operator fun get(id: K) =
        entries[id]

    @Synchronized
    fun entries(): List<RegisteredComponent<K, V>> =
        java.util.List.copyOf(entries.values)

    @Synchronized
    fun values(): Collection<V> =
        java.util.List.copyOf(entries.values.map { it.value })

    @Synchronized
    fun clear() {
        requireIdle("clear the registry")
        entries.clear()
    }

    @Synchronized
    fun clearOwner(owner: RegistrationOwner) {
        requireIdle("clear an owner")
        entries.values.removeIf { it.owner === owner }
    }

}
