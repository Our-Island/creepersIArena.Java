package top.ourisland.creepersiarena.defaultcontent.economy.store

import net.kyori.adventure.text.Component
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.economy.*
import top.ourisland.creepersiarena.api.economy.cosmetic.CosmeticId
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticRegistry
import top.ourisland.creepersiarena.api.economy.cosmetic.ICosmeticService
import top.ourisland.creepersiarena.api.economy.store.IStoreRegistry
import top.ourisland.creepersiarena.api.economy.store.StoreDefinition
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.economy.store.StoreItemId
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.Namespace
import top.ourisland.creepersiarena.paper.api.PaperContent
import top.ourisland.creepersiarena.paper.api.PurchaseRecorder

internal object DefaultParticleStore {

    val STORE_ID: StoreId = StoreId.of(DefaultContentIds.key("particle_store"))

    private const val STORE_PATH = "game.stores.cia.particle_store"
    private const val COSMETICS_PATH = "game.cosmetics.particle-trail.cosmetics.cia"

    fun register(context: ExtensionContext) {
        val paper = context.requireService(PaperContent::class.java)
        val storeRegistry = context.requireService(IStoreRegistry::class.java)
        val cosmeticRegistry = context.requireService(ICosmeticRegistry::class.java)
        val cosmetics = context.requireService(ICosmeticService::class.java)
        val wallet = context.requireService(IWalletService::class.java)
        val currencies = context.requireService(ICurrencyRegistry::class.java)
        val abilities = context.requireService(IAbilityGate::class.java)
        val purchases = context.service(PurchaseRecorder::class.java)

        val yml = YamlConfiguration.loadConfiguration(
            paper.plugin().dataFolder
                    .toPath()
                    .resolve("config.yml")
                    .toFile(),
        )
        val storeSection = StrictConfig.section(
            yml,
            STORE_PATH,
            STORE_PATH
        )
        val title = StrictConfig.string(
            storeSection,
            "title",
            "粒子商店",
            "$STORE_PATH.title"
        )
        val rows = StrictConfig.integer(
            storeSection,
            "rows",
            6,
            "$STORE_PATH.rows"
        )

        require(rows in 1..6) {
            "Invalid value at $STORE_PATH.rows: expected 1..6"
        }
        storeRegistry.registerStore(
            paper.owner(),
            StoreDefinition(
                STORE_ID,
                Component.text(title ?: "粒子商店"),
                rows
            ),
        )

        val root = StrictConfig.section(
            yml,
            COSMETICS_PATH,
            COSMETICS_PATH
        ) ?: return
        for (key in root.getKeys(false)) {
            val path = "$COSMETICS_PATH.$key"
            val section = StrictConfig.section(root, key, path)
            requireNotNull(section) {
                "Missing cosmetic section at $path"
            }
            val cosmeticId = CosmeticId.of(DefaultContentIds.key(key))
            val cosmetic = cosmeticRegistry.cosmetic(cosmeticId)
            checkNotNull(cosmetic) {
                "Store item $path references an unregistered cosmetic $cosmeticId"
            }
            val free = StrictConfig.bool(section, "free", false, "$path.free")
                    || key == "none"
            val price = price(
                StrictConfig.section(
                    section,
                    "price",
                    "$path.price"
                ),
                "$path.price",
            )
            require(!(!free && price.amounts.isEmpty())) {
                "Non-free cosmetic at $path must declare a positive price"
            }
            storeRegistry.registerItem(
                paper.owner(),
                STORE_ID,
                DefaultParticleStoreItem(
                    StoreItemId.of(DefaultContentIds.key(key)),
                    cosmeticId,
                    cosmetic,
                    price,
                    wallet,
                    cosmetics,
                    currencies,
                    abilities,
                    purchases,
                    free,
                ),
            )
        }
    }

    private fun price(section: ConfigurationSection?, path: String): CurrencyCost {
        if (section == null) return CurrencyCost.free()
        val amounts = buildList {
            for (namespace in section.getKeys(false)) {
                val namespacePath = "$path.$namespace"
                val namespaceSection = StrictConfig.section(
                    section,
                    namespace,
                    namespacePath
                )
                requireNotNull(namespaceSection) { "Currency price must use namespaced sections at $namespacePath" }
                val parsedNamespace = Namespace(namespace)
                namespaceSection.getKeys(false).forEach {
                    val amountPath = "$namespacePath.$it"
                    val amount = StrictConfig.longValue(
                        namespaceSection,
                        it,
                        0L,
                        amountPath
                    )
                    require(amount > 0L) { "Invalid value at $amountPath: expected > 0" }
                    add(
                        CurrencyAmount(
                            CurrencyId.of(ContentId(parsedNamespace, it)),
                            amount,
                        ),
                    )
                }
            }
        }
        return CurrencyCost(amounts)
    }

}
