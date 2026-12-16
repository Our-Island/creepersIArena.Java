package top.ourisland.creepersiarena.core.command.suggestion

import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.api.ability.IAbilityAdmin
import top.ourisland.creepersiarena.api.economy.ICurrencyRegistry
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.store.IStoreRegistry
import top.ourisland.creepersiarena.core.extension.loading.PaperExtensions
import top.ourisland.creepersiarena.core.game.arena.ArenaManager
import top.ourisland.creepersiarena.core.job.JobManager
import top.ourisland.creepersiarena.game.api.GameModeId
import java.util.concurrent.CompletableFuture

/**
 * Suggestions sourced from runtime registries and managers.
 */
internal object RegistrySuggestions {

    fun jobIds(
        jobs: JobManager?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (jobs == null) return builder.buildFuture()
        val ids = jobs.allJobIds
                .map { it.asString() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun modeIds(
        modes: Set<GameModeId>?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (modes == null) return builder.buildFuture()
        val ids = modes
                .map { it.toString() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun arenaIds(
        arenas: ArenaManager?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (arenas == null) return builder.buildFuture()
        val ids = arenas.all
                .map { arena -> arena.id().value }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun currencyIds(
        registry: ICurrencyRegistry?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (registry == null) return builder.buildFuture()
        val ids = registry.currencies()
                .map { currency -> currency.id().asString() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun storeIds(
        registry: IStoreRegistry?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (registry == null) return builder.buildFuture()
        val ids = registry.stores()
                .map { store -> store.id().asString() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun cosmeticIds(
        registry: ICosmeticRegistry?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (registry == null) return builder.buildFuture()
        val ids = registry.cosmetics(null)
                .map { cosmetic -> cosmetic.id().asString() }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun abilityIds(
        admin: IAbilityAdmin?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (admin == null) return builder.buildFuture()
        val ids = admin.abilityIds()
                .map(AbilityId::asString)
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

    fun extensionIds(
        manager: PaperExtensions?,
        builder: SuggestionsBuilder,
    ): CompletableFuture<Suggestions> {
        if (manager == null) return builder.buildFuture()

        val ids = manager.registrations
                .map { loaded -> loaded.source.descriptor.id.value }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
        return CiaSuggestions.withPrefix(builder, ids)
    }

}
