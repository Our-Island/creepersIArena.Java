package top.ourisland.creepersiarena.api.game.team

import java.util.*

@JvmRecord
data class TeamId(val value: String) {

    init {
        require(pattern.matches(value)) { "Invalid team id: $value" }
    }

    fun number(): OptionalInt {
        if (!value.startsWith(PREFIX)) return OptionalInt.empty()
        val number = value.removePrefix(PREFIX).toIntOrNull() ?: return OptionalInt.empty()
        return if (number > 0) OptionalInt.of(number) else OptionalInt.empty()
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
