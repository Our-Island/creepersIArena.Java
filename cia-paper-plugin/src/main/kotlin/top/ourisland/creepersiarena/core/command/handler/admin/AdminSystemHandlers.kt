package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.CommandSender
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandHelpRenderer
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.config.Translations
import java.util.concurrent.CompletionStage

internal class AdminSystemHandlers(
    context: CommandHandlerContext,
    private val config: ConfigManager,
    private val translations: Translations,
    private val replies: AdminReplies,
    private val reload: () -> CompletionStage<Unit>,
) {

    private val messenger: CommandMessenger = context.messenger
    private val helpRenderer: CommandHelpRenderer = context.helpRenderer

    fun help(sender: CommandSender) {
        helpRenderer.adminHelp(sender)
    }

    fun language(sender: CommandSender, lang: String) {
        val cfg = this.config
        val trimmed = lang.trim()

        val ok = cfg.setGlobalNode("lang", trimmed)
        if (!ok) {
            messenger.error(sender, "Failed to write config.yml")
            return
        }

        cfg.reloadAll()
        translations.reload(config.globalConfig.lang)

        messenger.successMini(sender, "Default language set to: ${messenger.id(trimmed)}")
    }

    fun languageUsage(sender: CommandSender) {
        messenger.usage(sender, "/ciaa language <language_id>")
    }

    fun reload(sender: CommandSender) {
        val reply = replies.replyTo(sender)
        reload().whenComplete { _, failure ->
            reply {
                if (failure == null) messenger.success(sender, "Reloaded plugin runtime state.")
                else messenger.error(sender, failure.message ?: "Plugin reload failed.")
            }
        }
    }

}
