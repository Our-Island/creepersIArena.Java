package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.api.game.mutation.MutationId

class MutationTimer {

    private val clock = ScaledTickAccumulator()

    var type: MutationId = MutationId.NONE
        private set
    var idle = 0
        private set
    var remaining = 0
        private set

    val active: Boolean
        get() = !type.isNone

    fun start(effect: MutationId, duration: Int) {
        type = effect
        idle = 0
        remaining = duration.coerceAtLeast(0)
    }

    fun reset() {
        start(MutationId.NONE, 0)
        clock.reset()
    }

    fun failedRoll(counter: Int) {
        idle = counter.coerceAtLeast(0)
    }

    fun advance(ticks: Int): Boolean {
        if (ticks <= 0)
            return false
        if (!active) {
            idle += ticks
            return false
        }
        remaining = (remaining - ticks).coerceAtLeast(0)
        return remaining == 0
    }

    fun steps(scale: Double, limit: Int) =
        clock.steps(scale, limit)

    companion object {

        fun scale(value: Double): Double =
            when {
                value.isFinite() -> value.coerceAtLeast(1.0)
                else -> 1.0
            }

        fun <T> select(
            candidates: Iterable<T>,
            weight: (T) -> Int,
            roll: (Int) -> Int,
        ): T? {
            val weighted = candidates.mapNotNull { item ->
                val tickets = weight(item)
                when {
                    tickets > 0 -> item to tickets
                    else -> null
                }
            }
            val total = weighted.sumOf { it.second }
            if (total <= 0)
                return null
            var ticket = roll(total)
            weighted.forEach { (item, tickets) ->
                ticket -= tickets
                if (ticket < 0)
                    return item
            }
            return weighted.last().first
        }

    }

}
