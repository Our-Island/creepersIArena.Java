package top.ourisland.creepersiarena.api.economy

@JvmRecord
data class CurrencyAmount(
    val currencyId: CurrencyId?,
    val amount: Long
) {

    init {
        requireNotNull(currencyId) { "currencyId is null" }
    }

    fun positive(): Boolean = amount > 0

}
