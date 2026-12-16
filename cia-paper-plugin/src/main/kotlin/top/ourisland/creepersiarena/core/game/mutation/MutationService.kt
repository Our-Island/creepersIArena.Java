package top.ourisland.creepersiarena.core.game.mutation

import org.bukkit.Bukkit
import org.bukkit.World
import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.*
import top.ourisland.creepersiarena.api.game.mutation.*
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.GameModeId
import top.ourisland.creepersiarena.game.api.ParticipantSnapshot
import top.ourisland.creepersiarena.game.runtime.MutationTimer
import java.util.concurrent.ThreadLocalRandom

class MutationService(
    private val logger: Logger,
    private val games: () -> Creation?,
    private val roster: () -> ParticipantSnapshot?,
    private val arenaWorld: (ArenaId) -> World?,
    private val abilities: IAbilityGate,
    private val registry: MutationRegistry,
) : IAbility, IMutationEffectContext {

    private data class GameSessionMarker(
        val modeId: GameModeId,
        val arenaId: ArenaId
    )

    private val timer = MutationTimer()
    private var marker: GameSessionMarker? = null
    private var config = MutationConfig.defaults()
    private var preparingReload = false

    init {
        reloadConfig()
    }

    override val id: AbilityId
        get() = CoreAbilities.MUTATION

    internal fun deferResetWhilePreparing(action: () -> Unit) {
        check(!preparingReload)
        preparingReload = true
        try {
            action()
        } finally {
            preparingReload = false
        }
    }

    override fun reload(view: IAbilityConfigView?) {
        config = MutationConfig.load(view, logger)
        registry.reloadAll(view?.settingsSection())
        if (preparingReload) return
        when {
            !effectiveEnabled() ->
                reset(MutationResetReason.DISABLED)

            timer.active && registry.get(timer.type)?.enabled() != true ->
                reset(MutationResetReason.RELOAD)
        }
    }

    fun reloadConfig(): Unit =
        reload(abilities.config(id))

    fun reset(reason: MutationResetReason) {
        val type = timer.type
        try {
            registry.get(type)?.reset(this, reason, timer.active)
        } catch (failure: Throwable) {
            logger.warn("[Mutation] Effect reset failed for {}: {}", type, failure.message, failure)
        }
        timer.reset()
    }

    private fun currentMarker(): GameSessionMarker? {
        val game = game() ?: return null
        return GameSessionMarker(
            game.mode,
            game.arena
        )
    }

    private fun eligibleGame(): GameSessionMarker? {
        if (game() == null) return null
        if (!abilities.isEnabledForGame(id, "mutation_eligible_game")) return null
        return currentMarker()
    }

    fun tick() {
        val settings = config
        if (!effectiveEnabled())
            return reset(MutationResetReason.DISABLED)
        val current = eligibleGame()
        if (current == null) {
            reset(MutationResetReason.NO_ELIGIBLE_GAME)
            marker = null
            return
        }
        if (marker != null && marker != current) reset(MutationResetReason.GAME_CHANGED)
        marker = current

        if (timer.active) return tickActive(settings)
        timer.advance(1)
        if (timer.idle >= settings.idleAttemptTicks && !tryStart(settings)) {
            timer.failedRoll(settings.failedRollCounterValue)
        }
    }

    private fun tickActive(settings: MutationConfig) {
        val effect = registry.get(timer.type) ?: return reset(MutationResetReason.MANUAL)
        val steps = timer.steps(currentLogicalScale(), settings.maxLogicalStepsPerRun)
        if (steps <= 0) return
        try {
            effect.tick(this, steps)
        } catch (failure: Throwable) {
            logger.warn("[Mutation] Tick failed for {}: {}", timer.type, failure.message, failure)
            return reset(MutationResetReason.MANUAL)
        }
        if (timer.advance(steps)) reset(MutationResetReason.EXPIRED)
    }

    private fun tryStart(settings: MutationConfig): Boolean {
        val online = targets(MutationTargetScope.ACTIVE_GAME_PLAYERS).isNotEmpty()
        if (settings.requireOnlineTarget && !online) return false
        val selection = settings.selection
        val roll = if (online) {
            roll(selection.onlineRollMin, selection.onlineRollMax)
        } else {
            roll(selection.offlineRollMin, selection.offlineRollMax)
        }
        if (roll < selection.startMinInclusive) return false
        return start(pickEffect() ?: return false).kind == MutationTriggerResult.Kind.STARTED
    }

    private fun roll(min: Int, max: Int): Int =
        when {
            max <= min -> min
            else -> ThreadLocalRandom.current().nextInt(min, max + 1)
        }

    private fun pickEffect(): IMutationEffect? {
        val active = game()
        val context = MutationCandidateContext(
            active,
            active?.mode,
            active?.arena,
            timer.idle,
            targets(MutationTargetScope.ACTIVE_GAME_PLAYERS),
        )
        return MutationTimer.select(
            registry.effects(),
            { effect ->
                if (!effect.enabled()) return@select 0
                try {
                    if (effect.canStart(context)) effect.weight(context) else 0
                } catch (failure: Throwable) {
                    logger.warn(
                        "[Mutation] Candidate evaluation failed for {}: {}",
                        effect.type(),
                        failure.message,
                        failure,
                    )
                    0
                }
            },
            { ThreadLocalRandom.current().nextInt(it) },
        )
    }

    private fun start(effect: IMutationEffect): MutationTriggerResult = try {
        val result = effect.start(this)
        val type: MutationId = effect.type()
        timer.start(type, result.durationTicks)
        logger.info("[Mutation] Started {} for arena {}.", effect.type(), currentMarker())
        MutationTriggerResult.started(effect.type())
    } catch (failure: Throwable) {
        logger.warn("[Mutation] Failed to start {}: {}", effect.type(), failure.message, failure)
        try {
            effect.reset(this, MutationResetReason.MANUAL, false)
        } catch (cleanup: Throwable) {
            logger.warn(
                "[Mutation] Failed to clean up {} after start failure: {}",
                effect.type(),
                cleanup.message,
                cleanup,
            )
        }
        timer.reset()
        MutationTriggerResult.failed(
            effect.type(),
            "Failed to start mutation ${effect.type()}: ${failure.message}",
        )
    }

    fun trigger(): MutationTriggerResult {
        if (timer.active) {
            val type = timer.type
            reset(MutationResetReason.MANUAL)
            return MutationTriggerResult.cancelled(type)
        }

        if (!effectiveEnabled()) return MutationTriggerResult.disabled()
        marker = eligibleGame() ?: return MutationTriggerResult.noEligibleGame()
        return start(pickEffect() ?: return MutationTriggerResult.noEffect())
    }

    fun nudgeFromDeath(): Unit =
        nudge(config.deathNudgeTicks)

    fun nudge(ticks: Int) {
        if (timer.advance(ticks))
            reset(MutationResetReason.EXPIRED)
    }

    override fun logger(): Logger =
        logger

    override fun game(): Creation? =
        games()

    override fun world(): World? =
        game()?.arena?.let(arenaWorld)

    override fun clockMode(): MutationClockMode =
        config.clockMode

    override fun targets(scope: MutationTargetScope): Collection<Player> {
        if (scope == MutationTargetScope.ALL_ONLINE) {
            return java.util.List.copyOf(Bukkit.getOnlinePlayers())
        }

        val active = roster() ?: return emptyList()
        return active.players().keys.mapNotNull { player ->
            Bukkit.getPlayer(player.value)?.takeIf {
                it.isOnline && abilities.isEnabled(id, it, "mutation_target")
            }
        }
    }

    fun statusLine(adminEnabled: Boolean): String {
        val detail = registry.get(timer.type)?.status(this).orEmpty()
        val suffix = if (detail.isBlank()) detail else " $detail"
        val view = abilities.config(id)
        return "Mutation: enabled=${effectiveEnabled()} " +
                "configEnabled=${view.enabled(false)} " +
                "adminEnabled=$adminEnabled " +
                "active=${timer.type} " +
                "idle=${timer.idle} " +
                "remaining=${timer.remaining} " +
                "mode=${config.clockMode} " +
                "effects=${registry.size()}$suffix"
    }

    fun effectiveEnabled(): Boolean =
        abilities.isEnabledForGame(id, "mutation")

    private fun currentLogicalScale(): Double =
        if (!timer.active)
            1.0
        else
            MutationTimer.scale(
                registry.get(timer.type)?.logicalScale(this) ?: 1.0
            )

    fun gameSecondScale(): Double =
        currentLogicalScale()

    fun skillTickScale(): Double =
        currentLogicalScale()

    fun serverTickScale(): Double =
        currentLogicalScale()

    fun maxLogicalStepsPerRun(): Int =
        config.maxLogicalStepsPerRun

    fun clearPlayer(player: Player?): Unit =
        registry.clearPlayer(player)

}
