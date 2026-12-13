package top.ourisland.creepersiarena.core.game.regeneration

import org.bukkit.Bukkit
import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbility
import top.ourisland.creepersiarena.api.ability.IAbilityConfigView
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.game.player.PlayerState
import top.ourisland.creepersiarena.api.game.rest.IRestStateService
import top.ourisland.creepersiarena.core.utils.PlayerMotionChecks.isServerSideGrounded
import top.ourisland.creepersiarena.paper.api.ActiveGameView
import java.util.*
import kotlin.math.abs
import kotlin.math.hypot

class RegenerationService(
    private val logger: Logger,
    private val sessions: PlayerSessionStore,
    private val games: ActiveGameView,
    private val abilities: IAbilityGate,
) : IAbility, IRestStateService {

    private val rests = mutableMapOf<UUID, Rest>()
    private var config = RegenerationConfig.load(abilities.config(id()), logger)

    override fun id() =
        CoreAbilities.RESTING_REGENERATION

    override fun reload(view: IAbilityConfigView?) {
        config = RegenerationConfig.load(view, logger)
    }

    fun reloadConfig() =
        reload(abilities.config(id()))

    fun config(): RegenerationConfig =
        config

    fun tick() {
        val settings = config
        Bukkit.getOnlinePlayers().forEach { p ->
            val session = sessions.get(p)
            val game = games.active()
            if (!abilities.isEnabled(id(), p, "regeneration_tick")
                || session == null
                || game == null
                || settings.requireInGame() && session.state() != PlayerState.IN_GAME
                || p.uniqueId !in game.players()
                || !p.resting(settings)
            ) {
                breakRest(p, RegenerationBreakReason.NO_LONGER_ELIGIBLE)
                return@forEach
            }

            val rest = rests.getOrPut(p.uniqueId) { Rest() }
            rest.advance(
                session,
                game,
                settings.stages()
            )?.let { p.applyStage(it) }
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
            player.removePotionEffect(PotionEffectType.REGENERATION)
    }

    override fun clearRest(player: Player?) {
        if (player != null)
            rests.remove(player.uniqueId)
    }

    override fun clearAllRest() =
        clearAll()

    fun clearAll() {
        if (config.clearEffectOnBreak()) {
            rests.keys.forEach {
                Bukkit.getPlayer(it)?.removePotionEffect(PotionEffectType.REGENERATION)
            }
        }
        rests.clear()
    }

    fun clear(player: Player) =
        clearRest(player)

}
