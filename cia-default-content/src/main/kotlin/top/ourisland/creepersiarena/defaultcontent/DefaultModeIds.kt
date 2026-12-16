package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.game.api.GameModeId

internal object DefaultModeIds {

    const val BATTLE_VALUE = "cia:battle"
    const val STEAL_VALUE = "cia:steal"

    val BATTLE = GameModeId.parse(BATTLE_VALUE)
    val STEAL = GameModeId.parse(STEAL_VALUE)

}
