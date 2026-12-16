package top.ourisland.creepersiarena.core.economy.store

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.economy.store.*

class StoreServiceTest {

    @Test
    fun focusPreservesVisibleItemOrderAndCannotRevealHiddenItems() {
        fun item(path: String, state: StoreItemState) =
            object : IStoreItem {
                override fun id() =
                    StoreItemId.parse("core:$path")

                override fun state(context: StoreRenderContext) =
                    state

                override fun icon(context: StoreRenderContext) =
                    error("No inventory is open")

                override fun click(context: StoreClickContext) =
                    error("No click expected")
            }

        val first = item("first", StoreItemState.DISABLED)
        val hidden = item("hidden", StoreItemState.HIDDEN)
        val second = item("second", StoreItemState.LOCKED)
        val third = item("third", StoreItemState.OWNED)
        val items = listOf(first, hidden, second, third)
        val store = StoreDefinition(StoreId.parse("core:shop"), null, 1)
        val context = StoreRenderContext(null, store, 0)
        assertEquals(listOf(first, second, third), visibleItems(items, context, hidden.id()))
        assertEquals(listOf(third, first, second), visibleItems(items, context, third.id()))
    }

}
