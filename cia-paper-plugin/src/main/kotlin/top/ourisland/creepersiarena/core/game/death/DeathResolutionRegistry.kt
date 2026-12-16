package top.ourisland.creepersiarena.core.game.death

import top.ourisland.creepersiarena.api.game.death.*
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry
import top.ourisland.creepersiarena.core.identity.RegisteredComponent

class DeathResolutionRegistry(namespaces: NamespaceRegistry) : IDeathResolutionRegistry {

    private val resolvers =
        OwnedRegistry<DeathResolverId, IDeathCauseResolver>(namespaces)

    private val messageProviders =
        OwnedRegistry<DeathMessageProviderId, IDeathMessageProvider>(namespaces)

    private val cleanupParticipants =
        OwnedRegistry<DeathCleanupParticipantId, IDeathCleanupParticipant>(namespaces)

    override fun registerResolver(
        owner: RegistrationOwner,
        id: DeathResolverId,
        resolver: IDeathCauseResolver,
    ) {
        resolvers.register(owner, id, resolver)
    }

    override fun registerMessageProvider(
        owner: RegistrationOwner,
        id: DeathMessageProviderId,
        provider: IDeathMessageProvider,
    ) {
        messageProviders.register(owner, id, provider)
    }

    override fun registerCleanupParticipant(
        owner: RegistrationOwner,
        id: DeathCleanupParticipantId,
        participant: IDeathCleanupParticipant,
    ) {
        cleanupParticipants.register(owner, id, participant)
    }

    fun resolvers(): List<RegisteredComponent<DeathResolverId, IDeathCauseResolver>> =
        resolvers.entries()

    fun messageProviders(): List<RegisteredComponent<DeathMessageProviderId, IDeathMessageProvider>> =
        messageProviders.entries()

    fun cleanupParticipants(): List<RegisteredComponent<DeathCleanupParticipantId, IDeathCleanupParticipant>> =
        cleanupParticipants.entries()

    fun clearOwner(owner: RegistrationOwner) {
        resolvers.clearOwner(owner)
        messageProviders.clearOwner(owner)
        cleanupParticipants.clearOwner(owner)
    }

    fun clear() {
        resolvers.clear()
        messageProviders.clear()
        cleanupParticipants.clear()
    }

}
