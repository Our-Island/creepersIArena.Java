package top.ourisland.creepersiarena.api.economy.store

import net.kyori.adventure.text.Component

@ConsistentCopyVisibility
data class StoreDefinition private constructor(
    val id: StoreId,
    val title: Component,
    val rows: Int
) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            id: StoreId?,
            title: Component?,
            rows: Int
        ): StoreDefinition {
            requireNotNull(id) { "store id is null" }
            return StoreDefinition(
                id,
                title ?: Component.text(id.asString()),
                rows.coerceIn(1, 6)
            )
        }

    }

}
