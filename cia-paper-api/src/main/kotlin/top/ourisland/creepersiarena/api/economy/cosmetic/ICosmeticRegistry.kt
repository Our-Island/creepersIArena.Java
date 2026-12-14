package top.ourisland.creepersiarena.api.economy.cosmetic

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface ICosmeticRegistry {

    fun registerCosmetic(owner: RegistrationOwner, cosmetic: ICosmetic)

    fun cosmetics(slot: CosmeticSlot?): Collection<ICosmetic>

    fun cosmetic(cosmeticId: CosmeticId): ICosmetic?

}
