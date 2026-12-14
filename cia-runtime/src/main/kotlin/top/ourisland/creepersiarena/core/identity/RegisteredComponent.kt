package top.ourisland.creepersiarena.core.identity

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

@JvmRecord
data class RegisteredComponent<K : Any, T : Any>(
    val owner: RegistrationOwner,
    val id: K,
    val value: T
)
