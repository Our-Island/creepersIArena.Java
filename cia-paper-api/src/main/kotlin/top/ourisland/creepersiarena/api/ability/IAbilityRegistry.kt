package top.ourisland.creepersiarena.api.ability

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface IAbilityRegistry {

    fun registerAbility(
        owner: RegistrationOwner,
        vararg providers: IAbility
    ) {
        providers.forEach { registerAbility(owner, it) }
    }

    fun registerAbility(
        owner: RegistrationOwner,
        ability: IAbility
    )

    fun registerPolicy(
        owner: RegistrationOwner,
        vararg policies: IAbilityPolicy
    ) =
        policies.forEach { registerPolicy(owner, it) }

    fun registerPolicy(
        owner: RegistrationOwner,
        policy: IAbilityPolicy
    )

}
