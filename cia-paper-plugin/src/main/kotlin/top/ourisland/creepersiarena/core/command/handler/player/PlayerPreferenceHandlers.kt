package top.ourisland.creepersiarena.core.command.handler.player

import org.bukkit.command.CommandSender
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticSlot
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticService
import top.ourisland.creepersiarena.core.command.CommandParsers.asPlayer
import top.ourisland.creepersiarena.core.command.CommandParsers.parseBoolean
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.command.message.CommandPanel
import top.ourisland.creepersiarena.core.command.message.CommandUsage
import top.ourisland.creepersiarena.core.player.PlayerPreferenceService
import top.ourisland.creepersiarena.core.player.UserLanguageService

internal class PlayerPreferenceHandlers(
    context: CommandHandlerContext,
    private val languages: UserLanguageService,
    private val preferences: PlayerPreferenceService,
    private val cosmeticService: ICosmeticService,
) {

    private val messenger: CommandMessenger = context.messenger

    private fun usage(path: String, description: String) =
        CommandUsage(path, description).toMiniRow()

    fun preferenceUsage(sender: CommandSender) {
        messenger.panel(
            sender,
            CommandPanel.builder("Preferences")
                    .row(
                        usage(
                            "/cia pref language <default|en_us|zh_cn>",
                            "Change your personal language."
                        )
                    )
                    .row(
                        usage(
                            "/cia pref particles <true|false>",
                            "Enable or disable particle cosmetics for yourself."
                        )
                    )
                    .row(
                        usage(
                            "/cia pref scoreboard <true|false>",
                            "Enable or disable scoreboard UI preference."
                        )
                    )
                    .row(usage("/cia pref reset", "Reset command preferences to defaults."))
                    .build()
        )
    }

    fun preferenceLanguage(sender: CommandSender, languageId: String) {
        language(sender, languageId)
    }

    fun language(sender: CommandSender, languageId: String) {
        val p = asPlayer(sender) ?: return

        val ul = this.languages

        if (languageId.equals("default", ignoreCase = true)) {
            ul.set(p, null)
            messenger.success(p, "Language reset to the server default.")
            return
        }

        ul.set(p, languageId)
        messenger.successMini(p, "Language set to: ${messenger.id(languageId)}")
    }

    fun preferenceLanguageUsage(sender: CommandSender) {
        languageUsage(sender)
    }

    fun languageUsage(sender: CommandSender) {
        messenger.panel(
            sender,
            CommandPanel.builder("Language")
                    .row(usage("/cia language default", "Use the server default language."))
                    .row(usage("/cia language en_us", "Use English."))
                    .row(usage("/cia language zh_cn", "Use Simplified Chinese."))
                    .build()
        )
    }

    fun preferenceParticles(sender: CommandSender, token: String) {
        val enabled = parseBoolean(token)
        if (enabled == null) {
            messenger.errorMini(sender, "Invalid preference value: ${messenger.id(token)}")
            messenger.hint(sender, "Use true/false or on/off.")
            return
        }
        preferenceParticles(sender, enabled)
    }

    fun preferenceParticles(sender: CommandSender, enabled: Boolean) {
        val player = asPlayer(sender) ?: return

        preferences.particlesEnabled(player, enabled)
        if (!enabled) {
            val cosmetics = this.cosmeticService
            if (cosmetics.loaded(player.uniqueId)) {
                cosmetics.clearSelection(player.uniqueId, CosmeticSlot.PARTICLE_TRAIL)
            }
        }

        messenger.successMini(sender, "Particle preference is now ${messenger.bool(enabled)}")
        if (!enabled) messenger.hint(sender, "Your current particle trail selection was cleared.")
    }

    fun preferenceScoreboard(sender: CommandSender, token: String) {
        val enabled = parseBoolean(token)
        if (enabled == null) {
            messenger.errorMini(sender, "Invalid preference value: ${messenger.id(token)}")
            messenger.hint(sender, "Use true/false or on/off.")
            return
        }
        preferenceScoreboard(sender, enabled)
    }

    fun preferenceScoreboard(sender: CommandSender, enabled: Boolean) {
        val player = asPlayer(sender) ?: return

        preferences.scoreboardEnabled(player, enabled)
        messenger.successMini(sender, "Scoreboard preference is now ${messenger.bool(enabled)}")
        messenger.hint(sender, "This preference is saved and ready for scoreboard integrations.")
    }

    fun preferenceReset(sender: CommandSender) {
        val player = asPlayer(sender) ?: return

        this.preferences.reset(player)
        this.languages.set(player, null)
        messenger.success(sender, "Preferences reset to defaults.")
        preference(sender)
    }

    fun preference(sender: CommandSender) {
        val player = asPlayer(sender) ?: return

        val currentLanguage = languages.getOrNull(player)

        messenger.panel(
            sender,
            CommandPanel.builder("Preferences")
                    .row("<gray>Language:</gray> " + (currentLanguage?.let { messenger.id(it) }
                        ?: "<gold>server default</gold>"))
                    .row(
                        "<gray>Particles:</gray> ${
                            messenger.bool(
                                preferences.particlesEnabled(
                                    player
                                )
                            )
                        }"
                    )
                    .row(
                        "<gray>Scoreboard:</gray> ${
                            messenger.bool(
                                preferences.scoreboardEnabled(
                                    player
                                )
                            )
                        }"
                    )
                    .row("")
                    .row(
                        usage(
                            "/cia pref language <default|en_us|zh_cn>",
                            "Change your personal language."
                        )
                    )
                    .row(
                        usage(
                            "/cia pref particles <true|false>",
                            "Enable or disable particle cosmetics for yourself."
                        )
                    )
                    .row(
                        usage(
                            "/cia pref scoreboard <true|false>",
                            "Enable or disable scoreboard UI preference."
                        )
                    )
                    .row(usage("/cia pref reset", "Reset command preferences to defaults."))
                    .build()
        )
    }

}
