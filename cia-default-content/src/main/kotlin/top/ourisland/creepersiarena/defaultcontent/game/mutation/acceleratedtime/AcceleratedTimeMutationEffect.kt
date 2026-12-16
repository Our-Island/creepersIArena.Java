package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.SoundCategory
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.game.mutation.*
import top.ourisland.creepersiarena.api.game.mutation.MutationClockMode.*
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds
import java.util.*
import kotlin.random.Random

internal class AcceleratedTimeMutationEffect(
    plugin: Plugin,
    logger: Logger
) : IMutationEffect {

    private val tickRateController = AcceleratedTimeTickRateController(logger)
    private val worldController = AcceleratedTimeWorldController(logger)
    private val attributeController = AcceleratedTimeAttributeController(plugin, logger)
    private var config = AcceleratedTimeMutationConfig.defaults()
    private var activeRate = 20.0
    private var physicalTickRateApplied = false

    override fun configKey(): String =
        "accelerated-time"

    override fun type(): MutationId =
        TYPE

    override fun reload(effectSection: ConfigurationSection?, logger: Logger) {
        config = AcceleratedTimeMutationConfig.fromSection(effectSection)
    }

    override fun enabled(): Boolean =
        config.enabled

    override fun weight(context: MutationCandidateContext): Int =
        config.weight

    override fun start(context: IMutationEffectContext): MutationStartResult {
        activeRate = randomRate(config.tickRateMin, config.tickRateMax)
        physicalTickRateApplied = config.serverGlobalTickRateEnabled &&
                when (context.clockMode()) {
                    VANILLA_TICK_RATE,
                    AUTO -> tickRateController.applyTickRate(activeRate)

                    LOGICAL -> false
                }
        worldController.onStart(context.world(), config)
        val speedTargets = context.targets(config.speedTargetScope)
        attributeController.ensureApplied(speedTargets, config.movementSpeedAdd)
        broadcast(speedTargets, config.messages.randomStart())
        play(speedTargets, config.startSound)
        return MutationStartResult(config.durationTicks)
    }

    override fun tick(context: IMutationEffectContext, syntheticSteps: Int) {
        val speedTargets = context.targets(config.speedTargetScope)
        val timeTargets = context.targets(config.timeTargetScope)
        attributeController.ensureApplied(speedTargets, config.movementSpeedAdd)
        worldController.tick(
            context.world(),
            config,
            timeTargets.size,
            syntheticSteps,
        )
    }

    override fun reset(
        context: IMutationEffectContext,
        reason: Any,
        wasActive: Boolean,
    ) {
        if (wasActive) {
            val targets = context.targets(config.speedTargetScope)
            broadcast(targets, config.messages.randomEnd())
            play(targets, config.endSound)
        }
        attributeController.clearAll()
        tickRateController.resetToNormal()
        worldController.onReset(context.world(), config)
        activeRate = 20.0
        physicalTickRateApplied = false
    }

    override fun clearPlayer(player: Player) =
        attributeController.clear(player)

    override fun logicalScale(context: IMutationEffectContext): Double =
        when {
            physicalTickRateApplied -> 1.0
            else -> maxOf(1.0, activeRate / 20.0)
        }

    override fun status(context: IMutationEffectContext): String =
        "rate=%.2f physicalTickRate=%s".format(
            Locale.ROOT,
            activeRate,
            physicalTickRateApplied
        )

    private fun randomRate(min: Double, max: Double): Double =
        when {
            min.compareTo(max) == 0 -> min
            else -> Random.nextDouble(min, max)
        }

    private fun broadcast(targets: Collection<Player>, message: String) {
        val component = Component.text(message, NamedTextColor.GRAY)
        targets.forEach { it.sendMessage(component) }
    }

    private fun play(
        targets: Collection<Player>,
        sound: AcceleratedTimeSoundConfig,
    ) =
        targets.forEach {
            try {
                it.playSound(
                    it.location,
                    sound.sound,
                    SoundCategory.PLAYERS,
                    sound.volume,
                    sound.pitch,
                )
            } catch (_: IllegalArgumentException) {
            }
        }

    companion object {

        val TYPE: MutationId = MutationId.of(DefaultContentIds.key("accelerated_time"))

    }

}
