package top.ourisland.creepersiarena.core.economy.cosmetic

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticSlot
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmetic
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry

class CosmeticRegistry(
    private val logger: Logger,
    namespaces: NamespaceRegistry,
) : ICosmeticRegistry {

    private val cosmetics = OwnedRegistry<CosmeticId, ICosmetic>(namespaces)

    override fun registerCosmetic(owner: RegistrationOwner, cosmetic: ICosmetic) {
        cosmetics.register(owner, cosmetic.id(), cosmetic)
        logger.info(
            "[Cosmetic] Registered {} by {}.",
            cosmetic.id(),
            owner.extensionId(),
        )
    }

    override fun cosmetics(slot: CosmeticSlot?): Collection<ICosmetic> =
        cosmetics.values().filter { slot == null || it.slot() == slot }

    override fun cosmetic(cosmeticId: CosmeticId): ICosmetic? =
        cosmetics.get(cosmeticId)?.value

    fun clearOwner(owner: RegistrationOwner) {
        cosmetics.clearOwner(owner)
    }

}
