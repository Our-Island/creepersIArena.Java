package top.ourisland.creepersiarena.api.game.mutation

enum class MutationClockMode {

    AUTO,
    VANILLA_TICK_RATE,
    LOGICAL;

    companion object {

        @JvmStatic
        fun fromConfig(raw: String?): MutationClockMode {
            if (raw == null) return AUTO
            require(!raw.all(Character::isWhitespace)) {
                "MutationClockMode must not be blank"
            }
            return try {
                valueOf(raw.trim { it <= ' ' }.uppercase())
            } catch (cause: IllegalArgumentException) {
                throw IllegalArgumentException("Invalid MutationClockMode value: $raw", cause)
            }
        }

    }

}
