package top.ourisland.creepersiarena.core.config

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.Plugin
import org.slf4j.Logger
import top.ourisland.creepersiarena.core.config.model.ArenaConfig
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import top.ourisland.creepersiarena.core.config.model.SkillConfig
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path

/**
 * Loads and writes plugin configurations using Bukkit [YamlConfiguration].
 */
class ConfigManager(
    private val plugin: Plugin,
    private val logger: Logger,
) {

    @get:JvmName("dataDir")
    val dataDir: Path = plugin.dataFolder.toPath()

    data class Snapshot(
        val global: GlobalConfig,
        val arena: ArenaConfig,
        val skill: SkillConfig,
    )

    @Volatile
    var snapshot = Snapshot(
        GlobalConfig.defaults(),
        ArenaConfig.empty(),
        SkillConfig.defaults()
    )
        private set

    @get:JvmName("globalConfig")
    val globalConfig get() = snapshot.global

    @get:JvmName("arenaConfig")
    val arenaConfig get() = snapshot.arena

    @get:JvmName("skillConfig")
    val skillConfig get() = snapshot.skill

    fun checkpoint(): Runnable {
        val previous = snapshot
        return Runnable { snapshot = previous }
    }

    fun loadCore() {
        val path = dataDir.resolve("config.yml")
        val yaml = YamlConfiguration()
        if (Files.exists(path)) {
            yaml.load(path.toFile())
        } else {
            checkNotNull(plugin.getResource("config.yml")).bufferedReader().use { yaml.load(it) }
        }
        snapshot = snapshot.copy(global = GlobalConfig.fromYaml(yaml))
    }

    fun reloadAll() {
        ensureDataDir()
        copyDefaultIfAbsent("config.yml")
        copyDefaultIfAbsent("arena.yml")
        copyDefaultIfAbsent("skill.yml")

        snapshot = Snapshot(loadGlobal(), loadArena(), loadSkill())
    }

    fun setGlobalNode(node: String, value: Any?): Boolean =
        setNode("config.yml", node, value)

    fun setArenaNode(node: String, value: Any?): Boolean =
        setNode("arena.yml", node, value)

    fun setSkillNode(node: String, value: Any?): Boolean =
        setNode("skill.yml", node, value)

    private fun setNode(
        filename: String,
        node: String,
        value: Any?
    ): Boolean {
        ensureDataDir()
        copyDefaultIfAbsent(filename)

        val p = dataDir.resolve(filename)
        return try {
            val yml = p.readYaml()
            yml.set(node, value)
            yml.save(p.toFile())
            true
        } catch (t: Throwable) {
            logger.warn(
                "[Config] Failed to write {} node={} value={}: {}",
                filename,
                node,
                value,
                t.message,
                t
            )
            false
        }
    }

    fun listGlobalKeys(): List<String> =
        listKeys("config.yml")

    fun listArenaKeys(): List<String> =
        listKeys("arena.yml")

    fun listSkillKeys(): List<String> =
        listKeys("skill.yml")

    private fun listKeys(filename: String): List<String> {
        ensureDataDir()
        copyDefaultIfAbsent(filename)

        val p = dataDir.resolve(filename)
        return try {
            val yml = p.readYaml()
            val out = ArrayList<String>()
            collectKeys(yml, "", out)
            out.sort()
            out
        } catch (t: Throwable) {
            logger.warn("[Config] Failed to list keys for {}: {}", filename, t.message, t)
            listOf()
        }
    }

    private fun collectKeys(
        sec: ConfigurationSection?,
        prefix: String,
        out: MutableList<String>
    ) {
        if (sec == null) return
        sec.getKeys(false).forEach {
            val full = if (prefix.isEmpty()) it else "$prefix.$it"
            out.add(full)
            collectKeys(sec.getConfigurationSection(it), full, out)
        }
    }

    fun getGlobalNode(node: String): Any? =
        getNode("config.yml", node)

    fun getArenaNode(node: String): Any? =
        getNode("arena.yml", node)

    fun getSkillNode(node: String): Any? =
        getNode("skill.yml", node)

    fun globalNodeExists(node: String): Boolean =
        nodeExists("config.yml", node)

    fun arenaNodeExists(node: String): Boolean =
        nodeExists("arena.yml", node)

    fun skillNodeExists(node: String): Boolean =
        nodeExists("skill.yml", node)

    fun globalSection(node: String): Boolean =
        sectionNode("config.yml", node)

    fun arenaSection(node: String): Boolean =
        sectionNode("arena.yml", node)

    fun skillSection(node: String): Boolean =
        sectionNode("skill.yml", node)

    private fun getNode(filename: String, node: String): Any? {
        ensureDataDir()
        copyDefaultIfAbsent(filename)

        val p = dataDir.resolve(filename)
        return try {
            val yml = p.readYaml()
            yml.get(node)
        } catch (t: Throwable) {
            logger.warn("[Config] Failed to read {} node={}: {}", filename, node, t.message, t)
            null
        }
    }

    private fun nodeExists(filename: String, node: String): Boolean {
        ensureDataDir()
        copyDefaultIfAbsent(filename)

        val p = dataDir.resolve(filename)
        return try {
            val yml = p.readYaml()
            yml.contains(node)
        } catch (t: Throwable) {
            logger.warn("[Config] Failed to check {} node={}: {}", filename, node, t.message, t)
            false
        }
    }

    private fun sectionNode(filename: String, node: String): Boolean {
        ensureDataDir()
        copyDefaultIfAbsent(filename)

        val p = dataDir.resolve(filename)
        return try {
            val yml = p.readYaml()
            yml.isConfigurationSection(node)
        } catch (t: Throwable) {
            logger.warn("[Config] Failed to inspect {} node={}: {}", filename, node, t.message, t)
            false
        }
    }

    private fun ensureDataDir() {
        try {
            Files.createDirectories(dataDir)
        } catch (e: IOException) {
            logger.error("[Config] Cannot create plugin data directory: {}", dataDir, e)
        }
    }

    private fun copyDefaultIfAbsent(filename: String) {
        val dest = dataDir.resolve(filename)
        if (Files.exists(dest)) return

        try {
            plugin.getResource(filename).use { input: InputStream? ->
                if (input == null) {
                    logger.warn(
                        "[Config] Default resource {} not found in jar, creating empty file.",
                        filename
                    )
                    Files.writeString(dest, "# $filename\n")
                    return
                }
                Files.copy(input, dest)
                logger.info("[Config] Generated default {}", dest.fileName)
            }
        } catch (e: IOException) {
            logger.error("[Config] Failed to generate default {}", filename, e)
        }
    }

    private fun loadGlobal(): GlobalConfig {
        logger.info("[Config] Loading global config...")
        val path = dataDir.resolve("config.yml")
        return GlobalConfig.fromYaml(path.readYaml())
    }

    private fun loadArena(): ArenaConfig {
        logger.info("[Config] Loading arena config...")
        val path = dataDir.resolve("arena.yml")
        return ArenaConfig.fromYaml(path.readYaml())
    }

    private fun loadSkill(): SkillConfig {
        logger.info("[Config] Loading skill config...")
        val path = dataDir.resolve("skill.yml")
        return SkillConfig.fromYaml(path.readYaml())
    }

}

internal fun Path.readYaml() =
    YamlConfiguration().apply {
        load(this@readYaml.toFile())
    }
