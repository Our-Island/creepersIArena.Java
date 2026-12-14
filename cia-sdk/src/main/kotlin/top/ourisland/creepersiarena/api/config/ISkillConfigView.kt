package top.ourisland.creepersiarena.api.config

import top.ourisland.creepersiarena.api.skill.SkillId

interface ISkillConfigView {

    fun cooldownSeconds(
        skillId: SkillId,
        defaultValue: Int
    ): Int

    fun getInt(
        skillId: SkillId?,
        key: String?,
        defaultValue: Int
    ): Int

    fun getLong(
        skillId: SkillId?,
        key: String?,
        defaultValue: Long
    ): Long

    fun getDouble(
        skillId: SkillId?,
        key: String?,
        defaultValue: Double
    ): Double

    fun getBoolean(
        skillId: SkillId?,
        key: String?,
        defaultValue: Boolean
    ): Boolean

}
