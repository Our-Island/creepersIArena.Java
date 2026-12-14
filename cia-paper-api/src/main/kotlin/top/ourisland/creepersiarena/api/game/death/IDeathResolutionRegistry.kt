package top.ourisland.creepersiarena.api.game.death

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface IDeathResolutionRegistry {

    fun registerResolver(
        owner: RegistrationOwner,
        id: DeathResolverId,
        resolver: IDeathCauseResolver
    )

    fun registerMessageProvider(
        owner: RegistrationOwner,
        id: DeathMessageProviderId,
        provider: IDeathMessageProvider
    )

    fun registerCleanupParticipant(
        owner: RegistrationOwner,
        id: DeathCleanupParticipantId,
        participant: IDeathCleanupParticipant
    )

}
