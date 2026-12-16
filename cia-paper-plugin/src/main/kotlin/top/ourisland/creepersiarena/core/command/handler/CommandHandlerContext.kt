package top.ourisland.creepersiarena.core.command.handler

import top.ourisland.creepersiarena.core.command.message.CommandHelpRenderer
import top.ourisland.creepersiarena.core.command.message.CommandMessenger

internal class CommandHandlerContext {

    val messenger = CommandMessenger()
    val helpRenderer = CommandHelpRenderer(messenger)

}
