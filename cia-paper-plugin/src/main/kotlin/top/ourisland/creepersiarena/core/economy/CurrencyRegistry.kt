package top.ourisland.creepersiarena.core.economy

import org.slf4j.Logger
import top.ourisland.creepersiarena.api.economy.CurrencyId
import top.ourisland.creepersiarena.api.economy.ICurrency
import top.ourisland.creepersiarena.api.economy.ICurrencyRegistry
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry

class CurrencyRegistry(
    private val logger: Logger,
    namespaces: NamespaceRegistry,
) : ICurrencyRegistry {

    private val currencies = OwnedRegistry<CurrencyId, ICurrency>(namespaces)

    override fun registerCurrency(owner: RegistrationOwner, currency: ICurrency) {
        currencies.register(owner, currency.id(), currency)
        logger.info(
            "[Economy] Registered currency {} by {}.",
            currency.id(),
            owner.extensionId(),
        )
    }

    override fun currencies(): Collection<ICurrency> =
        currencies.values()

    override fun currency(id: CurrencyId): ICurrency? =
        currencies.get(id)?.value

    fun clearOwner(owner: RegistrationOwner) {
        currencies.clearOwner(owner)
    }

}
