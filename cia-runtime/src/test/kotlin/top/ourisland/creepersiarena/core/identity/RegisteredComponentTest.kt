package top.ourisland.creepersiarena.core.identity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.extension.api.ExtensionId
import top.ourisland.creepersiarena.game.api.Namespace
import java.lang.reflect.InvocationTargetException

class RegisteredComponentTest {

    private val owner = RegistrationOwnerAuthority.issue(
        ExtensionId("custom-extension"),
        Namespace("custom")
    )

    @Test
    fun retainsTypedOwnerAndId() {
        val id = JobId.parse("custom:job")
        val component = RegisteredComponent(owner, id, "value")

        assertEquals(owner, component.owner)
        assertEquals(id, component.id)
        assertEquals("value", component.value)
    }

    @Test
    fun rejectsNullOwnerIdAndValue() {
        val constructor = RegisteredComponent::class.java.constructors.single()
        val valid = arrayOf<Any?>(owner, JobId.parse("custom:job"), "value")
        valid.indices.forEach {
            val args = valid.copyOf()
            args[it] = null
            val failure = assertThrows<InvocationTargetException> {
                constructor.newInstance(*args)
            }
            assertInstanceOf(
                NullPointerException::class.java,
                failure.cause
            )
        }
    }

}
