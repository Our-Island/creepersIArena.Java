package top.ourisland.creepersiarena.core.identity

import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.game.api.Namespace

class NamespaceRegistry {

    private val core = RegistrationOwnerAuthority.core()
    private val owners = linkedMapOf(core.namespace() to core)

    fun coreOwner() =
        core

    @Synchronized
    fun claim(owner: RegistrationOwner) {
        RegistrationOwnerAuthority.requireRuntimeIssued(owner)
        val namespace = owner.namespace()
        require(namespace.value != "minecraft") { "The minecraft namespace is reserved" }
        require(namespace != core.namespace() || owner === core) { "The core namespace is reserved" }
        val existing = owners.putIfAbsent(namespace, owner) ?: return
        check(existing === owner) {
            "Extension \"${owner.extensionId().value}\" cannot claim namespace " +
                    "\"${namespace.value}\"; it is already owned by \"${existing.extensionId().value}\"."
        }
    }

    @Synchronized
    fun release(owner: RegistrationOwner) {
        RegistrationOwnerAuthority.requireRuntimeIssued(owner)
        if (owner !== core && owners[owner.namespace()] === owner)
            owners.remove(owner.namespace())
    }

    @Synchronized
    fun requireOwnership(owner: RegistrationOwner, namespace: Namespace) {
        RegistrationOwnerAuthority.requireRuntimeIssued(owner)
        require(owners[namespace] === owner) {
            "Registration owner $owner does not own namespace ${namespace.value}"
        }
    }

    @Synchronized
    fun owner(namespace: Namespace) =
        owners[namespace]

    @Synchronized
    fun claims(): Map<Namespace, RegistrationOwner> =
        java.util.Map.copyOf(owners)

}
