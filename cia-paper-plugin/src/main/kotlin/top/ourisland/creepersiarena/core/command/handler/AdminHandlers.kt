package top.ourisland.creepersiarena.core.command.handler

import top.ourisland.creepersiarena.core.command.handler.admin.*

internal class AdminHandlers(
    val system: AdminSystemHandlers,
    val game: GameAdminHandlers,
    val controls: GameControlHandlers,
    val ability: AbilityAdminHandlers,
    val economy: EconomyAdminHandlers,
    val store: StoreAdminHandlers,
    val extension: ExtensionAdminHandlers,
    val config: ConfigAdminHandlers,
    val database: DatabaseAdminHandlers,
)
