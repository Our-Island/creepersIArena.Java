package top.ourisland.creepersiarena.game.runtime

import org.slf4j.Logger
import top.ourisland.creepersiarena.game.api.GameClock
import top.ourisland.creepersiarena.game.api.GameSeconds
import top.ourisland.creepersiarena.game.api.GameTicks
import java.util.*
import java.util.concurrent.CompletableFuture
import java.util.function.Consumer
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val TICKS_PER_SECOND = 20L

class ScaledTickAccumulator {

    var remainder = 0.0
        private set

    fun steps(scale: Double, maxSteps: Int): Int {
        remainder += scale.takeIf { it.isFinite() && it > 0 } ?: 1.0
        val count = floor(remainder).toInt().coerceAtMost(maxSteps.coerceAtLeast(1))
        remainder = (remainder - count).coerceAtLeast(0.0)
        return count
    }

    fun regenerationSteps(serverScale: Double, factor: Double, maxSteps: Int): Int =
        steps(
            serverScale * factor.coerceAtLeast(0.0),
            maxOf(maxSteps, ceil(factor).toInt())
        )

    fun reset() {
        remainder = 0.0
    }

}

private val GameSeconds.ticks: Long
    get() = Math.multiplyExact(value, TICKS_PER_SECOND)

data class ClockMetrics(
    val tick: GameTicks,
    val remainder: Double,
    val subscriptions: Int,
    val latePulses: Long,
)

class LogicalClock(
    private val logger: Logger,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) : GameClock, AutoCloseable {

    private val lock = Any()
    private val scale = ScaledTickAccumulator()
    private val waits = TreeMap<Long, MutableSet<CompletableFuture<Void>>>()
    private val timers = mutableSetOf<Timer>()
    private var current = 0L
    private var closed = false
    private var lastPulse: TimeMark? = null
    private var latePulses = 0L

    private inner class Timer(
        val interval: Long,
        val listener: Consumer<GameTicks>,
    ) : AutoCloseable {

        var next = Math.addExact(current, interval)

        fun reschedule(): Boolean =
            synchronized(lock) {
                if (this !in timers)
                    return false
                when {
                    Long.MAX_VALUE - next < interval -> timers.remove(this)
                    else -> next += interval
                }
                return true
            }

        override fun close() {
            synchronized(lock) { timers.remove(this) }
        }

    }

    override fun now() =
        synchronized(lock) { GameTicks(current) }

    override fun deadlineAfter(duration: GameSeconds) =
        GameTicks(Math.addExact(now().value, duration.ticks))

    override fun await(duration: GameSeconds) =
        awaitUntil(deadlineAfter(duration))

    override fun awaitUntil(deadline: GameTicks): CompletableFuture<Void> =
        synchronized(lock) {
            val result = CompletableFuture<Void>()
            val tick = deadline.value

            when {
                closed -> result.cancel(false)
                tick <= current -> result.complete(null)
                else -> {
                    val bucket = waits.getOrPut(tick) { mutableSetOf() }
                    bucket.add(result)
                    result.whenComplete { _, _ ->
                        synchronized(lock) {
                            bucket.remove(result)
                            if (bucket.isEmpty()) waits.remove(tick, bucket)
                        }
                    }
                }
            }

            result
        }

    override fun every(
        period: GameSeconds,
        listener: Consumer<GameTicks>
    ): AutoCloseable =
        synchronized(lock) {
            require(period.value > 0)
            check(!closed)
            Timer(period.ticks, listener).also(timers::add)
        }

    fun metrics() =
        synchronized(lock) {
            ClockMetrics(
                GameTicks(current),
                scale.remainder,
                timers.size + waits.values.sumOf { it.size },
                latePulses
            )
        }

    /** Called by the single server pulse owner once per 20 physical ticks. */
    fun pulse(
        multiplier: Double,
        limit: Int,
        step: Runnable
    ) {
        val count = synchronized(lock) {
            check(!closed)
            val elapsed = lastPulse?.elapsedNow()
            if (elapsed != null && elapsed > 1050.milliseconds) latePulses++
            lastPulse = timeSource.markNow()
            scale.steps(multiplier, limit)
        }

        repeat(count) {
            advance(TICKS_PER_SECOND)
            step.run()
        }
    }

    internal fun advance(ticks: Long) {
        require(ticks in 1..TICKS_PER_SECOND)
        val ready = mutableListOf<CompletableFuture<Void>>()
        val due = mutableListOf<Timer>()
        val tick = synchronized(lock) {
            check(!closed)
            current = Math.addExact(current, ticks)
            while (waits.isNotEmpty() && waits.firstKey() <= current) {
                ready.addAll(waits.pollFirstEntry().value)
            }
            timers.filterTo(due) { it.next <= current }
            GameTicks(current)
        }

        ready.forEach { it.complete(null) }
        due.forEach {
            if (!it.reschedule()) return@forEach

            try {
                it.listener.accept(tick)
            } catch (error: Exception) {
                it.close()
                logger.error("Clock listener failed at tick {}", tick.value, error)
            }
        }
    }

    override fun close() {
        val pending = synchronized(lock) {
            closed = true
            timers.clear()
            waits.values.flatten().also { waits.clear() }
        }

        pending.forEach { it.cancel(false) }
    }

}
