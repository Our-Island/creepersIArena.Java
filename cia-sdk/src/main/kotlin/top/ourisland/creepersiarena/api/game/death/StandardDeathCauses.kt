package top.ourisland.creepersiarena.api.game.death

object StandardDeathCauses {

    @JvmField
    val GENERIC = DeathCauseId.accident("generic")

    @JvmField
    val CONTACT = DeathCauseId.accident("contact")

    @JvmField
    val DIRECT_HIT = DeathCauseId.accident("direct_hit")

    @JvmField
    val VOID = DeathCauseId.accident("void")

    @JvmField
    val FIRE = DeathCauseId.accident("fire")

    @JvmField
    val FALL = DeathCauseId.accident("fall")

    @JvmField
    val DROWNING = DeathCauseId.accident("drowning")

}
