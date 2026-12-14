package example.extension

import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.core.identity.CorePackageCaller
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace
import java.lang.reflect.InvocationTargetException

class RegistrationOwnerAuthorityExternalAccessTest {

    @Test
    fun nonCoreCallersCannotIssueRegistrationCapabilities() {
        assertThrows<SecurityException> { RegistrationOwnerAuthority.core() }
        assertThrows<SecurityException> {
            RegistrationOwnerAuthority.issue(
                ExtensionId("malicious-extension"),
                Namespace("malicious")
            )
        }
    }

    @Test
    fun corePackageInAnotherLoaderCannotIssueOwners() {
        val type = CorePackageCaller::class.java
        val bytes = type.getResourceAsStream("CorePackageCaller.class")!!.use { it.readBytes() }
        val loader = object : ClassLoader(type.classLoader) {
            fun define() =
                defineClass(type.name, bytes, 0, bytes.size)
        }
        val external = loader.define()
        val caller = external.getConstructor().newInstance()
        val failure = assertThrows<InvocationTargetException> {
            external.getMethod("request").invoke(caller)
        }
        assertInstanceOf(SecurityException::class.java, failure.cause)
    }

}
