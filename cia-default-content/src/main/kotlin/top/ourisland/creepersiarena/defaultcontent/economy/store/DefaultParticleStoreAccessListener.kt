package top.ourisland.creepersiarena.defaultcontent.economy.store

import org.bukkit.Location
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.economy.store.IStoreService
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.economy.store.StoreItemId
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities
import top.ourisland.creepersiarena.defaultcontent.economy.ParticleLocation
import top.ourisland.creepersiarena.defaultcontent.economy.particleLocation
import java.nio.file.Path

internal class DefaultParticleStoreAccessListener(
    private val stores: IStoreService,
    private val abilities: IAbilityGate,
    configPath: Path,
) : Listener {

    private val blockSources = loadSources(configPath)

    private fun loadSources(configPath: Path): List<BlockSource> {
        val yml = YamlConfiguration.loadConfiguration(configPath.toFile())
        val root = StrictConfig.section(
            yml,
            SOURCES_PATH,
            SOURCES_PATH
        ) ?: return emptyList()
        return root.getKeys(false).map { key ->
            val path = "$SOURCES_PATH.$key"
            val section = StrictConfig.section(root, key, path)
                ?: throw IllegalArgumentException("Missing store source section at $path")
            val type = StrictConfig.string(section, "type", null, "$path.type")
            require(type == "block") {
                "Invalid value at $path.type: expected block"
            }
            val location = section.particleLocation(path, defaultY = 0)
            val radius = StrictConfig.decimal(section, "radius", 1.5, "$path.radius")
            require(radius > 0.0) {
                "Invalid value at $path.radius: expected > 0"
            }
            val store = StrictConfig.string(section, "store", null, "$path.store")
            val item = StrictConfig.string(section, "item", null, "$path.item")
            BlockSource(
                location,
                radius,
                store?.let { StoreId.parse(it) } ?: DefaultParticleStore.STORE_ID,
                item?.let { StoreItemId.parse(it) },
            )
        }
    }

    @EventHandler
    fun onInteract(event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND) return
        val block = event.clickedBlock ?: return
        val player = event.player
        if (!abilities.isEnabled(
                DefaultContentAbilities.PARTICLE_STORE,
                player,
                "particle_store_source",
            )
        ) return
        val clicked = block.location
        val source = blockSources.firstOrNull { it.matches(clicked) } ?: return
        event.isCancelled = true
        when (val item = source.itemId) {
            null -> stores.openStore(player, source.storeId)
            else -> stores.openItem(player, source.storeId, item)
        }
    }

    private data class BlockSource(
        val point: ParticleLocation,
        val radius: Double,
        val storeId: StoreId,
        val itemId: StoreItemId?,
    ) {

        fun matches(location: Location): Boolean {
            val center = point.resolve() ?: return false
            return center.world == location.world && center.distanceSquared(location) <= radius * radius
        }

    }

    companion object {

        private const val SOURCES_PATH = "game.abilities.cia.particle_store.settings.sources"

    }

}
