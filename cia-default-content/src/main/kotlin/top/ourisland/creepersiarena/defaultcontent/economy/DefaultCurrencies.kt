package top.ourisland.creepersiarena.defaultcontent.economy

import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.economy.CurrencyId
import top.ourisland.creepersiarena.api.economy.ICurrency
import top.ourisland.creepersiarena.api.economy.ICurrencyRegistry
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.paper.api.PaperContent

internal object DefaultCurrencies {

    data class ConfiguredCurrency(
        val id: CurrencyId,
        val displayName: Component,
        val icon: ItemStack,
    ) : ICurrency {

        override fun id() =
            id

        override fun displayName() =
            displayName

        override fun icon() =
            icon

    }

    val GUNPOWDER = CurrencyId.of(DefaultContentIds.key("gunpowder"))
    val TNT = CurrencyId.of(DefaultContentIds.key("tnt"))

    private const val ROOT_PATH = "game.economy.currencies.cia"

    fun register(context: ExtensionContext) {
        val paper = context.requireService(PaperContent::class.java)
        val registry = context.requireService(ICurrencyRegistry::class.java)
        val yml = YamlConfiguration.loadConfiguration(
            paper.plugin().dataFolder.toPath().resolve("config.yml").toFile(),
        )
        val root = StrictConfig.section(
            yml,
            ROOT_PATH,
            ROOT_PATH
        )
        registerCurrency(
            paper,
            registry,
            root,
            "gunpowder",
            GUNPOWDER,
            "火药",
            Material.GUNPOWDER,
        )
        registerCurrency(
            paper,
            registry,
            root,
            "tnt",
            TNT,
            "TNT",
            Material.TNT
        )
    }

    private fun registerCurrency(
        paper: PaperContent,
        registry: ICurrencyRegistry,
        root: ConfigurationSection?,
        key: String,
        id: CurrencyId,
        fallbackName: String,
        fallbackIcon: Material,
    ) {
        val path = "$ROOT_PATH.$key"
        val section = StrictConfig.section(root, key, path)
        val displayName = StrictConfig.string(
            section,
            "display-name",
            fallbackName,
            "$path.display-name",
        )
        val icon = material(
            StrictConfig.string(section, "icon", null, "$path.icon"),
            fallbackIcon,
            "$path.icon",
        )
        registry.registerCurrency(
            paper.owner(),
            ConfiguredCurrency(
                id,
                Component.text(displayName ?: fallbackName),
                ItemStack(icon)
            ),
        )
    }

    private fun material(raw: String?, fallback: Material, path: String): Material {
        if (raw == null) return fallback
        require(raw.isNotBlank()) { "Invalid value at $path: material id cannot be blank" }
        val material = Material.matchMaterial(raw, false)
            ?: throw IllegalArgumentException("Invalid value at $path: unknown material id $raw")
        return material
    }

}
