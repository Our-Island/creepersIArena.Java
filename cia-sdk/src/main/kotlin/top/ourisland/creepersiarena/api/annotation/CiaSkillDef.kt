package top.ourisland.creepersiarena.api.annotation

import top.ourisland.creepersiarena.api.skill.SkillType

/** Nest the skill path under its job. Slots are zero-based and cooldowns use seconds. */
@MustBeDocumented
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class CiaSkillDef(
    val id: String,
    val job: String,
    val type: SkillType,
    val slot: Int,
    val defaultCooldown: Int = 0
)
