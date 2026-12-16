package top.ourisland.creepersiarena.api.economy

@ConsistentCopyVisibility
data class CurrencyCost private constructor(val amounts: List<CurrencyAmount>) {

    fun freeCost(): Boolean =
        amounts.isEmpty()

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(amounts: List<CurrencyAmount>?): CurrencyCost =
            CurrencyCost(java.util.List.copyOf(amounts.orEmpty()))

        @JvmStatic
        fun of(vararg amounts: CurrencyAmount?): CurrencyCost =
            invoke(amounts.filterNotNull().filter { it.positive() })

        @JvmStatic
        fun free(): CurrencyCost = CurrencyCost(emptyList())

    }

}
