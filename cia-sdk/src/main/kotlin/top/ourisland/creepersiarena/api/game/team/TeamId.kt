package top.ourisland.creepersiarena.api.game.team

@JvmRecord
data class TeamId(val value: String) {

    init {
        require(pattern.matches(value)) { "Invalid team id: $value" }
    }

    val number: Int?
        get() = when {
            !value.startsWith(PREFIX) -> null
            else -> value.removePrefix(PREFIX).toIntOrNull()?.takeIf { it > 0 }
        }

    override fun toString(): String =
        value

    companion object {

        private const val PREFIX = "team-"
        private val pattern = Regex("[a-z0-9][a-z0-9_-]*")

        @JvmStatic
        fun parse(value: String): TeamId =
            TeamId(value)

        @JvmStatic
        fun numbered(number: Int): TeamId {
            require(number > 0) { "Team number must be positive: $number" }
            return TeamId("$PREFIX$number")
        }

    }

}
