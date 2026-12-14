package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.Envelope
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.api.Receipt
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.channels.Channel

data class MailboxMetrics(
    val depth: Int,
    val highWater: Int,
    val oldestNanos: Long,
    val rejected: Long
)

internal class Pending(
    val input: Envelope,
    val origin: Origin = Origin.PUBLIC,
) {

    enum class Origin {

        PUBLIC,
        LIFECYCLE,
        COMPLETION,

    }

    var requiredEffects = 0
    val result = CompletableDeferred<Receipt>()
    val enqueued = System.nanoTime()

}

internal class SessionMailbox(private val revision: () -> Long) {

    private companion object {

        const val CAPACITY = 1024

    }

    private val queued = LinkedHashSet<Pending>()
    private val rejected = AtomicLong()
    private var peak = 0
    private val channel = Channel(CAPACITY, onUndeliveredElement = ::reject)

    fun offer(input: Envelope): Deferred<Receipt> {
        val item = Pending(input)
        val result = synchronized(queued) {
            queued.add(item)
            channel.trySend(item).also {
                if (it.isFailure) queued.remove(item)
                peak = maxOf(peak, queued.size)
            }
        }

        if (result.isFailure) {
            rejected.incrementAndGet()
            val outcome = if (result.isClosed) Outcome.CLOSED else Outcome.BUSY
            item.result.complete(Receipt(outcome, revision()))
        }

        return item.result
    }

    suspend fun deliver(
        input: Envelope,
        origin: Pending.Origin = Pending.Origin.COMPLETION,
    ): Pending {
        val item = Pending(input, origin)
        synchronized(queued) {
            queued.add(item)
            peak = maxOf(peak, queued.size)
        }
        channel.send(item)
        return item
    }

    suspend fun receive(): Pending =
        channel.receive().also { item ->
            synchronized(queued) { queued.remove(item) }
        }

    private fun reject(item: Pending) {
        synchronized(queued) { queued.remove(item) }
        rejected.incrementAndGet()
        item.result.complete(Receipt(Outcome.CLOSED, revision()))
    }

    fun close() =
        channel.cancel()

    fun rejected() =
        rejected.incrementAndGet()

    fun metrics() =
        synchronized(queued) {
            val age = queued.firstOrNull()?.let { System.nanoTime() - it.enqueued } ?: 0L
            MailboxMetrics(queued.size, peak, age, rejected.get())
        }

}
