package top.ourisland.creepersiarena.api.skill.event

import org.bukkit.event.block.Action
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import top.ourisland.creepersiarena.api.skill.event.impl.InteractEvent
import top.ourisland.creepersiarena.api.skill.event.impl.TickEvent

class TriggersTest {

    private fun context(event: ISkillEvent, tick: Long = 0) =
        SkillContext(
            player = null,
            plugin = null,
            event = event,
            sourceItem = null,
            sourceSkillId = null,
            nowTick = tick,
            skillConfig = null
        )

    @Test
    fun interactionTriggersMatchOnlyTheirSide() {
        val rightClick = context(InteractEvent(Action.RIGHT_CLICK_AIR, true))
        val leftClick = context(InteractEvent(Action.LEFT_CLICK_BLOCK, true))

        assertTrue(Triggers.interactRightClick().matches(rightClick))
        assertFalse(Triggers.interactRightClick().matches(leftClick))
        assertTrue(Triggers.interactLeftClick().matches(leftClick))
        assertFalse(Triggers.interactLeftClick().matches(rightClick))
    }

    @Test
    fun tickTriggerRequiresPositivePeriodAndExactMultiple() {
        val tick20 = context(TickEvent(20), 20)
        val tick21 = context(TickEvent(21), 21)

        assertTrue(Triggers.tickEvery(10).matches(tick20))
        assertFalse(Triggers.tickEvery(10).matches(tick21))
        assertFalse(Triggers.tickEvery(0).matches(tick20))
        assertFalse(Triggers.tickEvery(-5).matches(tick20))
    }

}
