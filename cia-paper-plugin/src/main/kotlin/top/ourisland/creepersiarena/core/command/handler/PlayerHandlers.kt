package top.ourisland.creepersiarena.core.command.handler

import top.ourisland.creepersiarena.core.command.handler.player.*

internal class PlayerHandlers(
    val help: PlayerHelpHandlers,
    val game: PlayerGameHandlers,
    val preference: PlayerPreferenceHandlers,
    val economy: PlayerEconomyHandlers,
    val store: PlayerStoreHandlers,
    val cosmetic: PlayerCosmeticHandlers,
)
