package top.ourisland.creepersiarena.core.identity

import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace

object RegistrationOwnerAuthority {

    private val callers = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
    private val core = Owner(ExtensionId("core"), Namespace.CORE)

    @JvmStatic
    fun core(): RegistrationOwner {
        requireCoreCaller()
        return core
    }

    @JvmStatic
    fun issue(extensionId: ExtensionId, namespace: Namespace): RegistrationOwner {
        requireCoreCaller()
        require(namespace != Namespace.CORE) { "The core namespace is reserved" }
        require(namespace.value != "minecraft") { "The minecraft namespace is reserved" }
        return Owner(extensionId, namespace)
    }

    private fun requireCoreCaller() {
        val authority = RegistrationOwnerAuthority::class.java
        val caller = callers.walk { frames ->
            frames
                    .map { it.declaringClass }
                    .filter { it !== authority }
                    .findFirst()
                    .orElseThrow()
        }
        if (caller.classLoader !== authority.classLoader ||
            !caller.name.startsWith("top.ourisland.creepersiarena.core.")
        ) {
            throw SecurityException("Registration owners can only be issued by the CIA core runtime")
        }
    }

    internal fun requireRuntimeIssued(owner: RegistrationOwner) {
        if (owner !is Owner) {
            throw SecurityException("Registration owner was not issued by the CIA core runtime")
        }
    }

    private class Owner(
        private val id: ExtensionId,
        private val namespace: Namespace
    ) : RegistrationOwner {

        override fun extensionId() =
            id

        override fun namespace() =
            namespace

        override fun toString() =
            "${id.value}[${namespace.value}]"

    }

}
