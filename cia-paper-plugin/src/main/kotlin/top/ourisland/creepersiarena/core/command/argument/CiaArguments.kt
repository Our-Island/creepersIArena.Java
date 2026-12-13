package top.ourisland.creepersiarena.core.command.argument

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.economy.CurrencyId
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.game.arena.ArenaId
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.core.command.CommandParsers
import top.ourisland.creepersiarena.core.command.model.ConfigTarget

private typealias Context = CommandContext<CommandSourceStack>

object CiaArguments {

    fun sender(ctx: Context) =
        ctx.source.sender

    fun hasPermission(source: CommandSourceStack, permission: String) =
        source.sender.hasPermission(permission)

    fun word(name: String) =
        Commands.argument(name, StringArgumentType.word())

    fun ciaKey(name: String) =
        Commands.argument(name, CiaKeyArgument.ciaKey())

    fun jobId(ctx: Context, name: String) =
        JobId.of(CiaKeyArgument.get(ctx, name))

    fun currencyId(ctx: Context, name: String) =
        CurrencyId.of(CiaKeyArgument.get(ctx, name))

    fun storeId(ctx: Context, name: String) =
        StoreId.of(CiaKeyArgument.get(ctx, name))

    fun cosmeticId(ctx: Context, name: String) =
        CosmeticId.of(CiaKeyArgument.get(ctx, name))

    fun modeId(ctx: Context, name: String) =
        GameModeId.of(CiaKeyArgument.get(ctx, name))

    fun abilityId(ctx: Context, name: String) =
        AbilityId.of(CiaKeyArgument.get(ctx, name))

    fun arenaId(ctx: Context, name: String) =
        ArenaId.parse(StringArgumentType.getString(ctx, name))

    fun teamId(ctx: Context, name: String) =
        CommandParsers.parseTeamId(StringArgumentType.getString(ctx, name))

    fun configTarget(ctx: Context, name: String) =
        ConfigTarget.parse(StringArgumentType.getString(ctx, name))

}
