package top.ourisland.creepersiarena.api.skill.event.impl

import top.ourisland.creepersiarena.api.skill.event.ISkillEvent
import top.ourisland.creepersiarena.api.skill.event.SkillEventType

@JvmRecord
data class TickEvent(val nowTick: Long) : ISkillEvent {

    override fun type(): SkillEventType =
        SkillEventType.TICK

}
