package top.ourisland.creepersiarena.core.command.handler.admin

import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.database.IDatabaseService
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime
import top.ourisland.creepersiarena.core.command.handler.CommandHandlerContext
import top.ourisland.creepersiarena.core.command.message.CommandMessenger
import top.ourisland.creepersiarena.core.command.message.CommandPanel
import top.ourisland.creepersiarena.paper.api.PaperTasks
import java.lang.ref.WeakReference

class DatabaseAdminHandlers(
    context: CommandHandlerContext,
) {

    private val rt: BootstrapRuntime = context.runtime
    private val messenger: CommandMessenger = context.messenger

    private fun repliesTo(sender: CommandSender): ((CommandSender) -> Unit) -> Unit {
        val tasks = PaperTasks.of(rt.plugin)
        if (sender !is Player) return { action -> tasks.global(0) { action(sender) } }

        val id = sender.uniqueId
        val connection = WeakReference(sender)

        return { action ->
            tasks.entity(id, 0) {
                connection.get()?.takeIf { it.isOnline }?.let(action)
            }
        }
    }

    fun databaseUnavailable(sender: CommandSender) {
        messenger.error(sender, "Database service is not available.")
    }

    fun databaseTables(sender: CommandSender, database: IDatabaseService) {
        val reply = repliesTo(sender)

        database.read { connection ->
            val names = ArrayList<String>()
            val metadata = connection.metaData
            val pattern = database.tablePrefix() + "%"
            metadata.getTables(
                null,
                null,
                pattern,
                arrayOf("TABLE")
            ).use {
                while (it.next()) {
                    names.add(it.getString("TABLE_NAME"))
                }
            }
            names.sort()
            names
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

    fun databaseStatus(sender: CommandSender, database: IDatabaseService) {
        messenger.panel(
            sender,
            CommandPanel.builder("Database")
                    .row("<gray>Type:</gray> ${messenger.id(database.type())}")
                    .row("<gray>Table prefix:</gray> ${messenger.id(database.tablePrefix())}")
                    .row("<gray>Ready:</gray> ${messenger.yesNo(database.ready())}")
                    .row("<gray>Connection:</gray> <yellow>checking...</yellow>")
                    .build()
        )
        databasePing(sender, database)
    }

    fun databasePing(sender: CommandSender, database: IDatabaseService) {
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
