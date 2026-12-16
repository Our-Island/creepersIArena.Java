package top.ourisland.creepersiarena.api.economy.cosmetic

@ConsistentCopyVisibility
data class ParticleSchedule private constructor(val intervalTicks: Int) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(intervalTicks: Int): ParticleSchedule =
            ParticleSchedule(intervalTicks.coerceAtLeast(1))

    }

}
