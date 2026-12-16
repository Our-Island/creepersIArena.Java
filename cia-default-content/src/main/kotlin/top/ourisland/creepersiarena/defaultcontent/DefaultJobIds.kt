package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.api.job.JobId

internal object DefaultJobIds {

    const val CREEPER_VALUE = "cia:creeper"
    const val MOISON_VALUE = "cia:moison"
    const val AVENGER_VALUE = "cia:avenger"
    const val BLOODLINE_VALUE = "cia:bloodline"
    const val GOLEM_VALUE = "cia:golem"
    const val WOLONG_VALUE = "cia:wolong"
    const val YSAHAN_VALUE = "cia:ysahan"

    val CREEPER = JobId.parse(CREEPER_VALUE)
    val MOISON = JobId.parse(MOISON_VALUE)
    val AVENGER = JobId.parse(AVENGER_VALUE)
    val BLOODLINE = JobId.parse(BLOODLINE_VALUE)
    val GOLEM = JobId.parse(GOLEM_VALUE)
    val WOLONG = JobId.parse(WOLONG_VALUE)
    val YSAHAN = JobId.parse(YSAHAN_VALUE)

    val all = listOf(AVENGER, BLOODLINE, CREEPER, GOLEM, MOISON, WOLONG, YSAHAN)

}
