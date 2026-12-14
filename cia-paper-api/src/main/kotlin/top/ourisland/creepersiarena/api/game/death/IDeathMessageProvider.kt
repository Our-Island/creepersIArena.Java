package top.ourisland.creepersiarena.api.game.death

import net.kyori.adventure.text.Component
import java.util.*

fun interface IDeathMessageProvider {

    fun buildMessage(result: DeathResult): Optional<Component>

}
