package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.CommandSender
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityAdmin
import top.ourisland.creepersiarena.core.command.AdminRuntimeState
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.command.message.CommandPanel
import top.ourisland.creepersiarena.core.command.message.CommandUsage
import top.ourisland.creepersiarena.core.game.mutation.MutationResetReason
import top.ourisland.creepersiarena.core.game.mutation.MutationService
import top.ourisland.creepersiarena.core.game.regeneration.RegenerationService

internal class GameControlHandlers(
    context: CommandHandlerContext,
    private val adminState: AdminRuntimeState,
    private val regeneration: RegenerationService,
    private val mutations: MutationService,
    private val abilityAdmin: IAbilityAdmin,
) {

    private val messenger = context.messenger

    fun setCooldownFactor(sender: CommandSender, factor: Double) {
        if (!factor.isFinite() || factor < 0) {
            messenger.errorMini(sender, "Invalid factor: ${messenger.value(factor)}")
            return
        }

        adminState.cooldownFactor = factor

        messenger.successMini(sender, "Cooldown factor set to: <gold>${factor}x</gold>")
    }

    fun cooldownUsage(sender: CommandSender) {
        messenger.usage(sender, "/ciaa game cooldown <factor>")
    }

    fun regenerationStatus(sender: CommandSender) {

        val config = regeneration.config

        messenger.panel(
            sender,
            CommandPanel.builder("Regeneration")
                    .row("<gray>Runtime factor:</gray> <gold>${adminState.regenerationFactor}x</gold>")
                    .row("<gray>Require in game:</gray> ${messenger.yesNo(config.requireInGame)}")
                    .row("<gray>Require on ground:</gray> ${messenger.yesNo(config.requireOnGround)}")
                    .row("<gray>Clear effect on break:</gray> ${messenger.yesNo(config.clearEffectOnBreak)}")
                    .row("<gray>Configured stages:</gray> <gold>${config.stages.size}</gold>")
                    .row(
                        CommandUsage(
                            "/ciaa game regen <factor>",
                            "Set regeneration tick speed multiplier."
                        ).toMiniRow()
                    )
                    .build()
        )
    }

    fun setRegenerationFactor(sender: CommandSender, factor: Double) {
        if (!factor.isFinite() || factor < 0) {
            messenger.errorMini(sender, "Invalid factor: ${messenger.value(factor)}")
            return
        }

        adminState.regenerationFactor = factor

        if (factor == 0.0) regeneration.clearAll()
        messenger.successMini(sender, "Regeneration factor set to: <gold>${factor}x</gold>")
        if (factor == 0.0) {
            messenger.hint(
                sender,
                "A factor of 0 pauses resting regeneration ticking and clears current rest states."
            )
        }
    }

    fun triggerMutation(sender: CommandSender) {
        val result = mutations.trigger()
        messenger.info(sender, result.message)
        mutationStatus(sender)
    }

    fun mutationStatus(sender: CommandSender) {
        messenger.panel(
            sender,
            CommandPanel.builder("Mutation")
                    .row(statusLine(mutations.statusLine(mutationAdminEnabled())))
                    .row("<gray>Admin override:</gray> ${messenger.bool(mutationAdminEnabled())}")
                    .build()
        )
    }

    private fun statusLine(plain: String?): String =
        "<gray>${CommandMessenger.escape(plain)}</gray>"

    private fun mutationAdminEnabled() =
        abilityAdmin.adminEnabled(CoreAbilities.MUTATION)

    fun setMutationEnabled(sender: CommandSender, enabled: Boolean) {
        abilityAdmin.setAdminEnabled(CoreAbilities.MUTATION, enabled)

        if (!enabled) mutations.reset(MutationResetReason.ADMIN_DISABLED)
        messenger.successMini(sender, "Mutation admin override: ${messenger.bool(enabled)}")
        mutationStatus(sender)
    }

    fun entrance(sender: CommandSender, enabled: Boolean) {
        adminState.entranceAllowed = enabled
        messenger.successMini(sender, "Entrance is now ${messenger.bool(enabled)}")
    }

    fun entranceUsage(sender: CommandSender) {
        messenger.usage(sender, "/ciaa game entrance <true|false>")
    }

}
