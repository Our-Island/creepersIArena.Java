package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.Envelope
import top.ourisland.creepersiarena.game.api.Outcome
import top.ourisland.creepersiarena.game.api.Receipt
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.channels.Channel

data class MailboxMetrics(
    val depth: Int,
    val highWater: Int,
    val oldestNanos: Long,
    val rejected: Long
)

internal class Pending(val input: Envelope) {

    val result = CompletableFuture<Receipt>()
    val enqueued = System.nanoTime()

}

internal class SessionMailbox(private val revision: () -> Long) {

    private val queued = LinkedHashSet<Pending>()
    private val rejected = AtomicLong()
    private var peak = 0
    private val channel = Channel(Channel.UNLIMITED, onUndeliveredElement = ::reject)

    fun offer(input: Envelope): CompletableFuture<Receipt> {
        val item = Pending(input)

        synchronized(queued) {
            queued.add(item)
            peak = maxOf(peak, queued.size)
        }

        if (!channel.trySend(item).isSuccess) reject(item)
        return item.result
    }

    suspend fun receive(): Pending =
        channel.receive().also { item ->
            synchronized(queued) { queued.remove(item) }
        }

    fun reject(item: Pending) {
        synchronized(queued) { queued.remove(item) }
        rejected.incrementAndGet()
        item.result.complete(Receipt(Outcome.CLOSED, revision()))
    }

    fun close() =
        channel.cancel()

    fun rejected() =
        rejected.incrementAndGet()

    fun metrics() = synchronized(queued) {
        val age = queued.firstOrNull()?.let { System.nanoTime() - it.enqueued } ?: 0L
        MailboxMetrics(queued.size, peak, age, rejected.get())
    }

}
