package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.database.IDatabaseService
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.command.message.CommandPanel

internal class DatabaseAdminHandlers(
    context: CommandHandlerContext,
    private val replies: AdminReplies,
    private val database: IDatabaseService,
) {

    private val messenger: CommandMessenger = context.messenger

    private fun repliesTo(sender: CommandSender): ((CommandSender) -> Unit) -> Unit {
        val deliver = replies.replyTo(sender)
        return { action ->
            deliver {
                if (sender !is Player || sender.isOnline) action(sender)
            }
        }
    }

    fun tables(sender: CommandSender) {
        val reply = repliesTo(sender)

        database.read { connection ->
            val pattern = "${database.tablePrefix()}%"
            connection.metaData.getTables(
                null,
                null,
                pattern,
                arrayOf("TABLE")
            ).use { rows ->
                buildList {
                    while (rows.next()) add(rows.getString("TABLE_NAME"))
                    sort()
                }
            }
        }.whenComplete { tables, error ->
            reply { recipient ->
                if (error != null) {
                    messenger.errorMini(
                        recipient,
                        "Database tables lookup failed: ${messenger.value(error.message)}"
                    )
                    return@reply
                }
                val panel = CommandPanel.builder("Database Tables")
                panel.row("<gray>Total:</gray> <gold>${tables.size}</gold>")
                tables.forEach { table -> panel.row("<gray>•</gray> ${messenger.id(table)}") }
                messenger.panel(recipient, panel.build())
            }
        }
    }

    fun status(sender: CommandSender) {
        messenger.panel(
            sender,
            CommandPanel.builder("Database")
                    .row("<gray>Type:</gray> ${messenger.id(database.type())}")
                    .row("<gray>Table prefix:</gray> ${messenger.id(database.tablePrefix())}")
                    .row("<gray>Ready:</gray> ${messenger.yesNo(database.ready())}")
                    .row("<gray>Connection:</gray> <yellow>checking...</yellow>")
                    .build()
        )
        ping(sender)
    }

    fun ping(sender: CommandSender) {
        val reply = repliesTo(sender)

        database.read {
            it.createStatement().use { st -> st.execute("SELECT 1") }
            true
        }.whenComplete { ok, error ->
            reply {
                if (error == null && ok == true) {
                    messenger.success(it, "Database connection OK.")
                } else {
                    val reason = messenger.value(error?.message ?: "unknown")
                    messenger.errorMini(it, "Database connection failed: $reason")
                }
            }
        }
    }

}
