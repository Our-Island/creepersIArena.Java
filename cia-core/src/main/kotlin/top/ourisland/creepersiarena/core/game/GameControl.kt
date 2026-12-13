package top.ourisland.creepersiarena.core.game

import top.ourisland.creepersiarena.api.game.arena.ArenaId
import top.ourisland.creepersiarena.api.game.flow.action.GameAction
import top.ourisland.creepersiarena.api.game.mode.GameModeId

interface GameControl : ModeView {

    fun modeIds(): Set<GameModeId>

    fun hasMode(type: GameModeId): Boolean

    fun start(type: GameModeId, arena: ArenaId)

    fun startAuto(type: GameModeId)

    fun tick1s(): List<GameAction>

    fun rotateActive(reason: String): Boolean

    fun endActive()

}

interface GameLifecycle {

    fun tick1s()

    fun endGameAndBackToHub(reason: String)

    fun onReloadFixOnlinePlayers()

}
