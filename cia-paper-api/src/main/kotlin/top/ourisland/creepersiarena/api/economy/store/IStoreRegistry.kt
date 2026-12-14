package top.ourisland.creepersiarena.api.economy.store

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface IStoreRegistry {

    fun registerStore(
        owner: RegistrationOwner,
        store: StoreDefinition
    )

    fun registerItem(
        owner: RegistrationOwner,
        storeId: StoreId,
        item: IStoreItem
    )

    fun store(storeId: StoreId): StoreDefinition?

    fun stores(): Collection<StoreDefinition>

    fun items(storeId: StoreId): Collection<IStoreItem>

    fun item(
        storeId: StoreId?,
        itemId: StoreItemId
    ): IStoreItem?

}
