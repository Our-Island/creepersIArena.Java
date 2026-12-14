package top.ourisland.creepersiarena.api.skill.event

fun interface ITrigger {

    fun matches(ctx: SkillContext): Boolean

}
