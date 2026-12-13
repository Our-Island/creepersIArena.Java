package top.ourisland.creepersiarena.core.economy.cosmetic

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.economy.cosmetic.*
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService
import top.ourisland.creepersiarena.core.player.PlayerDataParticipant
import top.ourisland.creepersiarena.core.player.PlayerDataService
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class CosmeticService(
    private val logger: Logger,
    private val database: JdbcDatabaseService,
    private val playerData: PlayerDataService,
    private val registry: CosmeticRegistry,
    private val abilities: IAbilityGate,
) : ICosmeticService, PlayerDataParticipant {

    private data class Cosmetics(
        val unlocked: Set<CosmeticId>,
        val selected: Map<CosmeticSlot, CosmeticId>,
    )

    private val repository = CosmeticRepository(database)
    private val random = Random()
    private val suppressedUntil = ConcurrentHashMap<UUID, Long>()
    private val cosmetics = ConcurrentHashMap<UUID, Cosmetics>()
    private var tick = 0L
    private var radius = 15.0

    init {
        playerData.registerParticipant(this)
    }

    override fun load(playerId: UUID) {
        cosmetics[playerId] = Cosmetics(
            repository.loadUnlocks(playerId),
            repository.loadSelections(playerId),
        )
    }

    override fun unload(playerId: UUID) {
        cosmetics.remove(playerId)
        suppressedUntil.remove(playerId)
    }

    override fun flushAll() {
        database.runTransactionWork {
            for ((player, state) in cosmetics) {
                repository.saveUnlocks(it, player, state.unlocked)
            }
            for ((player, state) in cosmetics) {
                repository.saveSelections(it, player, state.selected)
            }
        }
    }

    fun tick() {
        val currentTick = ++tick
        if (!abilities.isEnabledForGame(CoreAbilities.COSMETIC_RUNTIME, "cosmetic_tick"))
            return

        Bukkit.getOnlinePlayers().forEach { tickParticleTrail(it, currentTick) }
    }

    private fun tickParticleTrail(player: Player, currentTick: Long) {
        if (!player.isOnline || isSuppressed(player)) return

        val id = selected(player.uniqueId, CosmeticSlot.PARTICLE_TRAIL) ?: return
        val cosmetic = registry.cosmetic(id) as? IParticleCosmetic ?: return

        val interval = cosmetic.schedule().intervalTicks()
        if (interval <= 0L || currentTick % interval != 0L) return

        val origin = player.location
        val recipients = viewers(origin)
        if (recipients.isEmpty()) return

        cosmetic.spawn(ParticleCosmeticContext(player, origin, recipients, random, currentTick))
    }

    private fun viewers(origin: Location): List<Player> {
        val world = origin.world ?: return emptyList()
        val limit = radius * radius
        return Bukkit.getOnlinePlayers().filter {
            it.isOnline
                    && it.world == world
                    && !(it.location.distanceSquared(origin) > limit)
        }
    }

    override fun loaded(playerId: UUID?) =
        playerId != null
                && playerData.loaded(playerId)
                && cosmetics.containsKey(playerId)

    override fun isUnlocked(playerId: UUID?, cosmeticId: CosmeticId?): Boolean =
        cosmeticId != null
                && loaded(playerId)
                && cosmetics[playerId]?.unlocked?.contains(cosmeticId) == true

    override fun unlock(playerId: UUID?, cosmeticId: CosmeticId?) {
        if (playerId == null || cosmeticId == null || !loaded(playerId))
            return

        val write = database
                .transaction {
                    repository.saveUnlock(it, playerId, cosmeticId)
                }
                .whenComplete { _, failure ->
                    if (failure != null) {
                        logger.warn(
                            "[Cosmetic] Failed to unlock {} for {}",
                            cosmeticId,
                            playerId,
                            failure
                        )
                    }
                }
        if (write.isCompletedExceptionally)
            return

        cosmetics.computeIfPresent(playerId) { _, state ->
            state.copy(unlocked = state.unlocked + cosmeticId)
        }
    }

    override fun selected(playerId: UUID?, slot: CosmeticSlot?): CosmeticId? =
        when {
            slot == null || !loaded(playerId) -> null
            else -> cosmetics[playerId]?.selected?.get(slot)
        }

    override fun select(
        playerId: UUID?,
        slot: CosmeticSlot?,
        cosmeticId: CosmeticId?
    ): Boolean =
        playerId != null
                && slot != null
                && cosmeticId != null
                && loaded(playerId)
                && registry.cosmetic(cosmeticId)?.slot() == slot
                && isUnlocked(playerId, cosmeticId)
                && updateSelection(playerId, slot, cosmeticId)

    override fun clearSelection(playerId: UUID?, slot: CosmeticSlot?) {
        if (playerId != null && slot != null && loaded(playerId))
            updateSelection(playerId, slot, null)
    }

    private fun updateSelection(
        player: UUID,
        slot: CosmeticSlot,
        id: CosmeticId?
    ): Boolean {
        val write = database
                .transaction {
                    repository.saveSelection(
                        it,
                        player,
                        slot,
                        id
                    )
                }
                .whenComplete { _, failure ->
                    if (failure != null) {
                        logger.warn("[Cosmetic] Failed to save {} for {}", slot, player, failure)
                    }
                }

        if (write.isCompletedExceptionally)
            return false
        cosmetics.computeIfPresent(player) { _, state ->
            val next = when (id) {
                null -> state.selected - slot
                else -> state.selected + (slot to id)
            }
            state.copy(selected = next)
        }
        return true
    }

    override fun suppress(player: Player?, reason: String?, ticks: Long) {
        if (player != null && ticks > 0)
            suppressedUntil[player.uniqueId] = tick + ticks
    }

    override fun isSuppressed(player: Player?): Boolean =
        player == null
                || (suppressedUntil[player.uniqueId] ?: 0) > tick

    fun viewerRadius(viewerRadius: Double) {
        radius = viewerRadius.coerceAtLeast(0.0)
    }

}
