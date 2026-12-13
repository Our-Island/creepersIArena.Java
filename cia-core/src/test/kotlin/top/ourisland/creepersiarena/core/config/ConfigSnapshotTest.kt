package top.ourisland.creepersiarena.core.config

import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.core.config.model.ArenaConfig
import top.ourisland.creepersiarena.core.config.model.GlobalConfig
import top.ourisland.creepersiarena.core.config.model.SkillConfig

class ConfigSnapshotTest {

    @Test
    fun providerWritesAndLaterYamlEditsCannotChangePublishedSettings() {
        val mode = GameModeId.parse("cia:battle")
        val skill = SkillId.parse("cia:creeper/fireworks")
        val yaml = YamlConfiguration().apply {
            set("game.modes.cia.battle.target", 42)
            set("arena.hall.mode", mode.asString())
            set("arena.hall.settings.points", listOf(1, 2))
            set("cia.creeper.fireworks.cooldown-seconds", 20)
        }
        val global = GlobalConfig.fromYaml(yaml)
        val arena = ArenaConfig.fromYaml(yaml).arenas.values.single()
        val skills = SkillConfig.fromYaml(yaml)

        yaml.set("game.modes.cia.battle.target", 0)
        yaml.set("arena.hall.settings.points", null)
        yaml.set("cia.creeper.fireworks.cooldown-seconds", 10)
        global.modeSection(mode)!!.set("target", 10)
        arena.settings!!.set("points", emptyList<Int>())

        assertEquals(42, global.modeInt(mode, "target", -1))
        assertEquals("game.modes.cia.battle", global.modeSection(mode)?.currentPath)
        assertEquals(listOf(1, 2), arena.settings?.getIntegerList("points"))
        assertEquals(20, skills.cooldownSeconds(skill, 0))
    }

}
