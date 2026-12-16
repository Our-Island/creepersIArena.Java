package top.ourisland.creepersiarena.api.economy.store

import net.kyori.adventure.text.Component

@ConsistentCopyVisibility
data class StoreClickResult private constructor(
    val type: StoreClickResultType,
    val message: Component?,
    val refresh: Boolean
) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            type: StoreClickResultType?,
            message: Component?,
            refresh: Boolean
        ): StoreClickResult =
            StoreClickResult(type ?: StoreClickResultType.NO_OP, message, refresh)

        @JvmStatic
        fun noOp(): StoreClickResult =
            StoreClickResult(StoreClickResultType.NO_OP, null, false)

        @JvmStatic
        fun disabled(message: Component?): StoreClickResult =
            StoreClickResult(StoreClickResultType.DISABLED, message, true)

        @JvmStatic
        fun selected(message: Component?): StoreClickResult =
            StoreClickResult(StoreClickResultType.SELECTED, message, true)

        @JvmStatic
        fun purchased(message: Component?): StoreClickResult =
            StoreClickResult(StoreClickResultType.PURCHASED, message, true)

        @JvmStatic
        fun notEnoughCurrency(message: Component?): StoreClickResult =
            StoreClickResult(StoreClickResultType.NOT_ENOUGH_CURRENCY, message, true)

        @JvmStatic
        fun error(message: Component?): StoreClickResult =
            StoreClickResult(StoreClickResultType.ERROR, message, true)

    }

}
