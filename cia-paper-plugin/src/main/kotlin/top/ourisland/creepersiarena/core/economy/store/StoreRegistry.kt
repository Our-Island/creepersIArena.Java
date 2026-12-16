package top.ourisland.creepersiarena.core.economy.store

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.economy.store.*
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry

class StoreRegistry(
    private val logger: Logger,
    private val namespaces: NamespaceRegistry,
) : IStoreRegistry {

    private val stores = OwnedRegistry<StoreId, StoreDefinition>(namespaces)

    private val items: MutableMap<StoreId, OwnedRegistry<StoreItemId, IStoreItem>> = LinkedHashMap()

    @Synchronized
    override fun registerStore(owner: RegistrationOwner, store: StoreDefinition) {
        stores.register(owner, store.id(), store)
        items.getOrPut(store.id()) { OwnedRegistry(namespaces) }
        logger.info(
            "[Store] Registered store {} by {}.",
            store.id(),
            owner.extensionId(),
        )
    }

    @Synchronized
    override fun registerItem(
        owner: RegistrationOwner,
        storeId: StoreId,
        item: IStoreItem,
    ) {
        if (stores.get(storeId) == null) {
            throw IllegalArgumentException("Cannot register item for unknown store " + storeId)
        }
        items.getOrPut(storeId) { OwnedRegistry(namespaces) }.register(
            owner,
            item.id(),
            item
        )
        logger.info(
            "[Store] Registered item {} in {} by {}.",
            item.id(),
            storeId,
            owner.extensionId(),
        )
    }

    override fun store(storeId: StoreId): StoreDefinition? =
        stores.get(storeId)?.value

    override fun stores(): Collection<StoreDefinition> =
        stores.values()

    @Synchronized
    override fun items(storeId: StoreId): Collection<IStoreItem> =
        items[storeId]?.values().orEmpty()

    @Synchronized
    override fun item(storeId: StoreId?, itemId: StoreItemId): IStoreItem? =
        items[storeId]?.get(itemId)?.value

    @Synchronized
    fun clearOwner(owner: RegistrationOwner) {
        val removedStores = stores.entries().filter { it.owner === owner }.map { it.id }
        stores.clearOwner(owner)
        items.values.forEach { registry -> registry.clearOwner(owner) }
        removedStores.forEach(items::remove)
        items.entries.removeIf { entry -> entry.value.entries().isEmpty() }
    }

}
