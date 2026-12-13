package top.ourisland.creepersiarena.core.game

import top.ourisland.creepersiarena.api.game.mode.GameModeId
import top.ourisland.creepersiarena.api.game.mode.IGameMode
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.RegisteredComponent

@JvmSuppressWildcards
interface ModeRegistry {

    fun registerMode(owner: RegistrationOwner, mode: IGameMode)

    fun validateModes(owner: RegistrationOwner, values: Collection<IGameMode>)

    fun registerModes(owner: RegistrationOwner, values: Collection<IGameMode>)

    fun registeredModes(): List<RegisteredComponent<GameModeId, IGameMode>>

    fun clearOwner(owner: RegistrationOwner)

    fun clearModes()

}
