package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules

import top.ourisland.creepersiarena.game.api.player.TickObservation
import java.util.*

data class Ore(
    val world: UUID,
    val x: Int,
    val y: Int,
    val z: Int
)

class MiningRound(private val cooldownSeconds: Int) {

    class Miner internal constructor(
        val player: UUID,
        val blue: Boolean
    )

    sealed interface Decision

    data object Ineligible : Decision

    data object Defending : Decision

    data class Cooling(val seconds: Int) : Decision

    inner class Claim internal constructor(
        val ore: Ore,
        val score: Int
    ) : Decision, AutoCloseable {

        fun failed() {
            synchronized(this@MiningRound) {
                if (pending[ore] === this)
                    failedWrites += ore
            }
        }

        override fun close() {
            synchronized(this@MiningRound) { pending.remove(ore, this) }
        }

    }

    private val miners = mutableMapOf<UUID, Miner>()
    private val cooldowns = mutableMapOf<UUID, Int>()
    private val failedWrites = mutableSetOf<Ore>()
    private val pending = mutableMapOf<Ore, Claim>()
    private var closed = false

    @Volatile
    var score: Int = 0
        private set

    @Synchronized
    fun join(player: UUID, blue: Boolean): Miner {
        check(!closed && player !in miners)
        return Miner(player, blue).also { miners[player] = it }
    }

    @Synchronized
    fun miner(player: UUID): Miner? =
        miners[player]

    @Synchronized
    fun leave(player: UUID) {
        miners.remove(player)
        cooldowns.remove(player)
    }

    @Synchronized
    fun claim(miner: Miner?, ore: Ore): Decision {
        if (closed || miner == null || miners[miner.player] !== miner)
            return Ineligible

        if (!miner.blue)
            return Defending

        cooldowns[miner.player]?.let {
            return Cooling(it)
        }

        if (ore in pending || ore in failedWrites)
            return Ineligible

        if (cooldownSeconds > 0)
            cooldowns[miner.player] = cooldownSeconds

        return Claim(ore, ++score).also { pending[ore] = it }
    }

    @Synchronized
    fun tick() {
        cooldowns.entries.removeIf { it.value == 1 }
        cooldowns.replaceAll { _, seconds -> seconds - 1 }
    }

    data class Frame(
        val score: Int,
        val pending: Boolean
    ) : TickObservation

    @Synchronized
    fun advance(target: Int, ending: Boolean): Frame {
        tick()
        if (ending || score >= target) closed = true
        return Frame(score, pending.isNotEmpty())
    }

    @Synchronized
    fun finish(): Boolean {
        closed = true
        return pending.isEmpty()
    }

}
