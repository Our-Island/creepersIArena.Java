package top.ourisland.creepersiarena.core.job.skill.runtime

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.config.ISkillConfigView
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.SkillType
import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.api.skill.runtime.SkillActivationRejectedException
import top.ourisland.creepersiarena.core.config.model.SkillConfig
import java.util.function.BooleanSupplier
import java.util.function.DoubleSupplier
import java.util.function.Supplier
import kotlin.math.ceil

class SkillRuntime(
    private val registry: SkillRegistry,
    @get:JvmName("store") val store: ISkillStateStore,
    private val cooldownFactor: DoubleSupplier,
    private val cooldownEnabled: BooleanSupplier,
    private val config: Supplier<out ISkillConfigView?>,
    private val abilities: Supplier<IAbilityGate?>,
) {

    fun handle(ctx: SkillContext) {
        val player = ctx.player()
        if (!isRuntimeEnabled(player, "skill_runtime")) return
        val skills = registry.skillsOf(player)
        if (skills.isEmpty()) return

        val playerId = player.uniqueId
        val now = ctx.nowTick()
        val factor = cooldownFactor.asDouble.takeIf { it.isFinite() && it >= 0 } ?: 1.0

        skills.forEach {
            if (it.type() == SkillType.ACTIVE && ctx.sourceSkillId() != it.id()) return@forEach
            if (!it.matches(ctx)) return@forEach

            val seconds =
                if (cooldownEnabled.asBoolean) {
                    val base = skillConfig().cooldownSeconds(it.id(), it.cooldownSeconds())
                    ceil(base.coerceAtLeast(0) * factor).toInt()
                } else
                    0
            if (seconds > 0 && store.isCoolingDown(playerId, it.id(), now)) return@forEach

            try {
                it.executor().execute(ctx, store)
            } catch (_: SkillActivationRejectedException) {
                return@forEach
            }

            if (seconds > 0)
                store.cooldownEndsAtTick(
                    playerId,
                    it.id(),
                    now + seconds * 20L
                )
        }
    }

    private fun ISkillDefinition.matches(context: SkillContext) =
        triggers()
                .orEmpty()
                .any {
                    try {
                        it?.matches(context) == true
                    } catch (_: Throwable) {
                        false
                    }
                }

    fun skillConfig(): ISkillConfigView =
        config.get() ?: SkillConfig.defaults()

    fun isRuntimeEnabled(player: Player, reason: String?): Boolean =
        abilities.get()?.isEnabled(
            CoreAbilities.SKILL_RUNTIME,
            player,
            reason ?: "skill_runtime",
        ) == true

}
