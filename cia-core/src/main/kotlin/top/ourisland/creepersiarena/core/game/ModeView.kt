package top.ourisland.creepersiarena.core.game

import top.ourisland.creepersiarena.api.game.mode.IModeAbilityPolicy
import top.ourisland.creepersiarena.api.game.mode.IModePlayerFlow
import top.ourisland.creepersiarena.api.game.mode.IModeRules
import top.ourisland.creepersiarena.api.game.mode.IModeTimeline
import top.ourisland.creepersiarena.paper.api.ActiveGameView

interface ModeView : ActiveGameView {

    fun rules(): IModeRules?

    fun timeline(): IModeTimeline?

    fun playerFlow(): IModePlayerFlow?

    fun modePolicies(): List<IModeAbilityPolicy> =
        listOf(rules(), timeline(), playerFlow()).filterIsInstance<IModeAbilityPolicy>()

}
