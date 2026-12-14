package top.ourisland.creepersiarena.api.game.mutation

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

fun interface IMutationRegistry {

    fun registerMutation(
        owner: RegistrationOwner,
        effect: IMutationEffect
    )

}
