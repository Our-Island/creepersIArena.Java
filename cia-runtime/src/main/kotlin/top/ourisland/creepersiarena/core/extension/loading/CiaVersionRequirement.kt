package top.ourisland.creepersiarena.core.extension.loading

internal class CiaVersionRequirement private constructor(
    private val expression: String,
    private val lower: Version?,
    private val upper: Version?
) {

    fun accepts(runtimeVersion: String): Boolean {
        val current = Version.parse(runtimeVersion)

        if (expression.first() !in "[(")
            return current == lower

        if (lower != null) {
            val comparison = current.compareTo(lower)
            if (comparison < 0 || comparison == 0 && expression.first() == '(')
                return false
        }

        if (upper == null)
            return true

        val comparison = current.compareTo(upper)
        return comparison < 0 || comparison == 0 && expression.last() == ']'
    }

    override fun toString() =
        expression

    companion object {

        fun parse(raw: String): CiaVersionRequirement {
            val text = raw.trim()
            require(text.isNotEmpty()) { "cia-version must not be blank" }
            val start = text.first() in "[("
            val end = text.last() in "])"
            if (!start && !end)
                return CiaVersionRequirement(text, Version.parse(text), null)
            require(start && end) { "Invalid CIA version range: $text" }

            val bounds = text.substring(1, text.lastIndex).split(',')
            require(bounds.size == 2) { "CIA version range must contain one comma: $text" }
            val (lower, upper) = bounds.map {
                it.trim().takeIf(String::isNotEmpty)?.let(Version::parse)
            }
            require(lower != null || upper != null) {
                "CIA version range must have at least one bound: $text"
            }
            require(lower == null || upper == null || lower <= upper) {
                "CIA version range lower bound exceeds upper bound: $text"
            }
            return CiaVersionRequirement(text, lower, upper)
        }

    }

}

private data class Version(
    val numbers: List<Int>,
    val qualifier: List<String>
) : Comparable<Version> {

    override fun compareTo(other: Version): Int {
        (0 until maxOf(numbers.size, other.numbers.size)).forEach {
            val left = numbers.getOrNull(it) ?: 0
            val result = left.compareTo(other.numbers.getOrNull(it) ?: 0)
            if (result != 0) return result
        }

        if (qualifier.isEmpty() || other.qualifier.isEmpty())
            return qualifier.isEmpty().compareTo(other.qualifier.isEmpty())

        qualifier
                .zip(other.qualifier)
                .forEach { (left, right) ->
                    val numeric = left.all(Char::isDigit)
                    val otherNumeric = right.all(Char::isDigit)
                    val result = when {
                        numeric && otherNumeric -> left.toInt().compareTo(right.toInt())
                        numeric -> -1
                        otherNumeric -> 1
                        else -> left.compareTo(right)
                    }

                    if (result != 0)
                        return result
                }

        return qualifier.size.compareTo(other.qualifier.size)
    }

    companion object {

        private val tokenPattern = Regex("[0-9A-Za-z]+")

        fun parse(raw: String): Version {
            require(raw.isNotBlank()) { "Version must not be blank" }
            val text = raw.trim().substringBefore('+')
            val core = text.substringBefore('-')
            val suffix = text.substringAfter('-', "")
            val numbers = core
                    .split('.')
                    .dropLastWhile { core.isNotEmpty() && it.isEmpty() }
                    .map {
                        require(it.isNotEmpty() && it.all(Char::isDigit)) {
                            "Invalid version: $raw"
                        }
                        try {
                            it.toInt()
                        } catch (cause: NumberFormatException) {
                            throw IllegalArgumentException(
                                "Invalid numeric version component: $raw",
                                cause
                            )
                        }
                    }
            val qualifier = suffix
                    .split('.', '-')
                    .dropLastWhile(String::isEmpty)
                    .map {
                        require(tokenPattern.matches(it)) { "Invalid version qualifier: $raw" }
                        it.lowercase()
                    }
            return Version(
                numbers.take(maxOf(1, numbers.indexOfLast { it != 0 } + 1)),
                qualifier
            )
        }

    }

}
