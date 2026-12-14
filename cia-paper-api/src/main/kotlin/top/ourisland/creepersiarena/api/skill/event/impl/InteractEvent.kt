package top.ourisland.creepersiarena.api.skill.event.impl

import org.bukkit.event.block.Action
import top.ourisland.creepersiarena.api.skill.event.ISkillEvent
import top.ourisland.creepersiarena.api.skill.event.SkillEventType

@JvmRecord
data class InteractEvent(
    val action: Action,
    val mainHand: Boolean
) : ISkillEvent {

    override fun type() =
        SkillEventType.INTERACT

}
