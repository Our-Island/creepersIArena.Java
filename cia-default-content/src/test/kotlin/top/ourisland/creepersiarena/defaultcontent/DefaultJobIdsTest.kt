package top.ourisland.creepersiarena.defaultcontent

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.job.JobId

class DefaultJobIdsTest {

    @Test
    fun exposesDefaultJobIdsOutsideCoreApi() {
        assertEquals(JobId.parse("cia:creeper"), DefaultJobIds.CREEPER)
        assertEquals("moison", DefaultJobIds.MOISON.path())
        assertEquals("cia:ysahan", DefaultJobIds.YSAHAN.asString())
    }

}
