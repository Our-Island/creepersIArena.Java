package top.ourisland.creepersiarena.game.runtime

import top.ourisland.creepersiarena.game.api.CommandId
import top.ourisland.creepersiarena.game.api.Envelope
import top.ourisland.creepersiarena.game.api.Outcome

internal class ReplayWindow(private val capacity: Int = 4096) {

    private val decisions = linkedMapOf<CommandId, Long>()
    private var expiredThrough = -1L

    fun check(input: Envelope): Outcome? =
        when {
            input.id in decisions -> Outcome.DUPLICATE
            input.observedRevision <= expiredThrough -> Outcome.STALE
            else -> null
        }

    fun remember(input: Envelope, revision: Long): Boolean {
        if (decisions.size == capacity) {
            val oldest = decisions.firstEntry()
            if (oldest.value == revision) return false

            decisions.pollFirstEntry()
            expiredThrough = maxOf(expiredThrough, oldest.value)
        }

        decisions[input.id] = input.observedRevision
        return true
    }

}
