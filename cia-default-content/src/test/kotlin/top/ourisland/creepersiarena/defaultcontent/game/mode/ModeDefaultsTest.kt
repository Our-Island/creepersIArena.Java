package top.ourisland.creepersiarena.defaultcontent.game.mode

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.defaultcontent.game.mode.battle.config.BattleModeConfig
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig

class ModeDefaultsTest {

    @Test
    fun absentConfigurationPreservesModeDefaultsAndReadyThresholds() {
        val points = mapOf(
            "1-2" to 100,
            "3-4" to 75,
            "5-7" to 60,
            "8-10" to 45,
            "11-14" to 30,
            "15+" to 20
        )
        assertEquals(
            BattleModeConfig.from(null),
            BattleModeConfig(
                600,
                8,
                4,
                true,
                false,
                4000,
                true,
                points
            )
        )
        val steal = StealModeConfig.from(null)
        assertEquals(
            steal,
            StealModeConfig(
                2,
                true,
                15,
                11,
                10,
                7,
                180,
                10,
                4,
                5,
                10,
                3,
                false,
                false
            )
        )
        assertEquals(
            listOf(2, 2, 2, 3, 3, 3, 4, 4, 5, 5, 6, 6),
            (0..11).map(steal::requiredReadyPlayers)
        )
    }

}
