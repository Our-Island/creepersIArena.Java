package top.ourisland.creepersiarena.api.game.mutation

enum class MutationTargetScope {

    ACTIVE_GAME_PLAYERS,
    ALL_ONLINE;

    companion object {

        @JvmStatic
        fun fromConfig(raw: String?): MutationTargetScope {
            if (raw == null) return ACTIVE_GAME_PLAYERS
            require(!raw.all(Character::isWhitespace)) {
                "MutationTargetScope must not be blank"
            }
            return try {
                valueOf(raw.trim { it <= ' ' }.uppercase())
            } catch (cause: IllegalArgumentException) {
                throw IllegalArgumentException("Invalid MutationTargetScope value: $raw", cause)
            }
        }

    }

}
