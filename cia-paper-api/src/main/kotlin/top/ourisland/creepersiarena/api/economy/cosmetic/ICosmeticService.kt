package top.ourisland.creepersiarena.api.economy.cosmetic

import org.bukkit.entity.Player
import java.util.*

interface ICosmeticService {

    fun loaded(playerId: UUID?): Boolean

    fun isUnlocked(
        playerId: UUID?,
        cosmeticId: CosmeticId?
    ): Boolean

    fun unlock(
        playerId: UUID?,
        cosmeticId: CosmeticId?
    )

    fun selected(
        playerId: UUID?,
        slot: CosmeticSlot?
    ): CosmeticId?

    fun select(
        playerId: UUID?,
        slot: CosmeticSlot?,
        cosmeticId: CosmeticId?
    ): Boolean

    fun clearSelection(
        playerId: UUID?,
        slot: CosmeticSlot?
    )

    fun suppress(
        player: Player?,
        reason: String?,
        ticks: Long
    )

    fun isSuppressed(player: Player?): Boolean

}
