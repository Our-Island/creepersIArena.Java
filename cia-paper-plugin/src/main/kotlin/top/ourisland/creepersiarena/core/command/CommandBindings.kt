package top.ourisland.creepersiarena.core.command

import top.ourisland.creepersiarena.api.ability.IAbilityAdmin
import top.ourisland.creepersiarena.api.economy.ICurrencyRegistry
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.store.IStoreRegistry
import top.ourisland.creepersiarena.core.command.handler.AdminHandlers
import top.ourisland.creepersiarena.core.command.handler.PlayerHandlers
import top.ourisland.creepersiarena.core.config.ConfigManager
import top.ourisland.creepersiarena.core.extension.loading.PaperExtensions
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.game.api.GameModeId

internal class CommandBindings(
    val player: PlayerHandlers,
    val admin: AdminHandlers,
    val jobs: JobManager,
    val playerModes: () -> Set<GameModeId>,
    val arenas: ArenaManager,
    val currencies: ICurrencyRegistry,
    val stores: IStoreRegistry,
    val cosmetics: ICosmeticRegistry,
    val abilityAdmin: IAbilityAdmin,
    val extensions: PaperExtensions,
    val config: ConfigManager,
)
