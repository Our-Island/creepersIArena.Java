package top.ourisland.creepersiarena.api.skill

import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore

fun interface ISkillExecutor {

    fun execute(
        ctx: SkillContext,
        store: ISkillStateStore
    )

}
