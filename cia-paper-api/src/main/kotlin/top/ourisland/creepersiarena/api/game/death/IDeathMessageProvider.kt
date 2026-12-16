package top.ourisland.creepersiarena.api.game.death

import net.kyori.adventure.text.Component

fun interface IDeathMessageProvider {

    fun buildMessage(result: DeathResult): Component?

}
