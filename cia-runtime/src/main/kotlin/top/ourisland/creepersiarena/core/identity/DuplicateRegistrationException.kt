package top.ourisland.creepersiarena.core.identity

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

class DuplicateRegistrationException(
    id: String,
    existingOwner: RegistrationOwner,
    existingProvider: Any?,
    newOwner: RegistrationOwner,
    newProvider: Any?
) : IllegalStateException(
    "Duplicate registration for $id; " +
            "existing owner=$existingOwner${provider(existingProvider)}, " +
            "new owner=$newOwner${provider(newProvider)}"
)

private fun provider(value: Any?): String {
    val type = value?.javaClass ?: return ""
    return " [provider=${type.simpleName.ifBlank { type.name }}]"
}
