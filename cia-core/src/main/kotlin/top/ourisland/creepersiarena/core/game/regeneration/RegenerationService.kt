package top.ourisland.creepersiarena.core.game.regeneration

import org.bukkit.Bukkit
import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.core.game.SessionRoster
import top.ourisland.creepersiarena.core.utils.PlayerMotionChecks.isServerSideGrounded
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.hypot

class RegenerationService(
    private val logger: Logger,
    private val tasks: PaperTasks,
    private val players: SessionRoster,
    private val abilities: IAbilityGate,
) : IAbility, IRestStateService {

    private val rests = ConcurrentHashMap<UUID, Rest>()
    private val generation = AtomicLong()

    @Volatile
    private var config = RegenerationConfig.load(abilities.config(id), logger)

    override val id: AbilityId
        get() = CoreAbilities.RESTING_REGENERATION

    override fun reload(view: IAbilityConfigView?) {
        config = RegenerationConfig.load(view, logger)
    }

    fun reloadConfig() =
        reload(abilities.config(id))

    fun config(): RegenerationConfig =
        config

    fun tick(steps: Int) {
        if (steps <= 0) return
        val epoch = generation.get()
        val local = mutableListOf<Player>()
        for (player in Bukkit.getOnlinePlayers()) {
            if (Bukkit.isOwnedByCurrentRegion(player)) {
                local += player
                continue
            }
            val entry = players.lookup(player)
            onOwner(player) { current ->
                val latest = players.lookup(current)
                if (epoch != generation.get() || latest?.session !== entry?.session ||
                    latest?.member?.connection != entry?.member?.connection ||
                    latest?.member?.participation != entry?.member?.participation
                ) return@onOwner
                repeat(steps) { advance(current) }
            }
        }
        repeat(steps) { local.forEach(::advance) }
    }

    private fun advance(player: Player) {
        val settings = config
        val entry = players.lookup(player)
        if (entry == null || entry.member.participation == null
            || settings.requireInGame() && entry.member.state != PlayerState.IN_GAME
            || !entry.roster.enabled(entry.member, id)
            || !player.resting(settings)
        ) {
            breakRest(player, RegenerationBreakReason.NO_LONGER_ELIGIBLE)
            return
        }

        val rest = rests.computeIfAbsent(player.uniqueId) { Rest() }
        rest.advance(entry.member.connection, entry.roster.session(), settings.stages())
                ?.let { player.applyStage(it) }
    }

    private fun onOwner(player: Player, action: (Player) -> Unit) {
        if (Bukkit.isOwnedByCurrentRegion(player)) {
            action(player)
            return
        }
        val id = player.uniqueId
        val task = tasks.later(
            player,
            { current, _ -> action(current) },
            null,
            1
        )
        task.completion()
                .whenComplete { result, failure ->
                    if (failure != null || result == TaskResult.REJECTED)
                        logger.error("Regeneration task failed for {}", id, failure)
                }
    }

    private fun Player.resting(settings: RegenerationConfig): Boolean {
        if (!isSneaking || settings.requireOnGround() && !isServerSideGrounded(this))
            return false
        if (isSprinting || isSwimming || isGliding || isFlying)
            return false
        val speed = velocity
        if (hypot(speed.x, speed.z) > settings.stationaryHorizontalEpsilon())
            return false
        return abs(speed.y) <= settings.maxVerticalDelta()
    }

    private fun Player.applyStage(stage: RegenerationStage) {
        addPotionEffect(
            PotionEffect(
                PotionEffectType.REGENERATION,
                stage.durationTicks(),
                stage.amplifier(),
                false,
                true,
                true,
            )
        )
        try {
            playSound(
                location,
                stage.sound(),
                SoundCategory.PLAYERS,
                stage.volume(),
                stage.pitch()
            )
        } catch (failure: IllegalArgumentException) {
            logger.warn(
                "[Regeneration] Invalid configured sound '{}': {}",
                stage.sound(),
                failure.message,
            )
        }
    }

    fun breakRest(player: Player?, reason: RegenerationBreakReason?) =
        breakRest(player, reason?.name)

    override fun breakRest(player: Player?, reason: String?) {
        if (player == null || rests.remove(player.uniqueId) == null)
            return
        if (config.clearEffectOnBreak())
            removeEffect(player)
    }

    private fun removeEffect(player: Player) {
        onOwner(player) {
            if (it.uniqueId !in rests.keys)
                it.removePotionEffect(PotionEffectType.REGENERATION)
        }
    }

    override fun clearRest(player: Player?) {
        if (player != null)
            rests.remove(player.uniqueId)
    }

    override fun clearAllRest() =
        clearAll()

    fun clearAll() {
        generation.incrementAndGet()
        val clearEffect = config.clearEffectOnBreak()
        rests.forEach { (id, rest) ->
            if (rests.remove(id, rest) && clearEffect)
                Bukkit.getPlayer(id)?.let(::removeEffect)
        }
    }

    fun clear(player: Player) =
        clearRest(player)

}
