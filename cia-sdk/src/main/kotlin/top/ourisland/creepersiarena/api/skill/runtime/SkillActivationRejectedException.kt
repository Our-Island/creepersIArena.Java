package top.ourisland.creepersiarena.api.skill.runtime

object SkillActivationRejectedException : RuntimeException(null, null, false, false) {

    @JvmStatic
    fun reject(): SkillActivationRejectedException = this

}
