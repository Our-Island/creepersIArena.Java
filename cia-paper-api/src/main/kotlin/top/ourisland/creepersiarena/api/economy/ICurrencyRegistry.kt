package top.ourisland.creepersiarena.api.economy

import top.ourisland.creepersiarena.api.identity.RegistrationOwner

interface ICurrencyRegistry {

    fun registerCurrency(owner: RegistrationOwner, currency: ICurrency)

    fun currencies(): Collection<ICurrency>

    fun currency(id: CurrencyId): ICurrency?

}
