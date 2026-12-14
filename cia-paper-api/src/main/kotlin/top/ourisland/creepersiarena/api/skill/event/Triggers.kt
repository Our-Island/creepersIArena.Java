package top.ourisland.creepersiarena.api.skill.event

import top.ourisland.creepersiarena.api.skill.event.impl.InteractEvent
import top.ourisland.creepersiarena.api.skill.event.impl.TickEvent

object Triggers {

    @JvmStatic
    fun interactRightClick() =
        ITrigger { (it.event as? InteractEvent)?.action?.isRightClick == true }

    @JvmStatic
    fun interactLeftClick() =
        ITrigger { (it.event as? InteractEvent)?.action?.isLeftClick == true }

    @JvmStatic
    fun tickEvery(periodTicks: Long) =
        ITrigger {
            val event = it.event
            event is TickEvent && periodTicks > 0 && event.nowTick % periodTicks == 0L
        }

}
