package top.ourisland.creepersiarena.api.skill

import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.metadata.SkillMetadata
import top.ourisland.creepersiarena.api.skill.event.ITrigger

interface ISkillDefinition {

    fun id(): SkillId =
        SkillMetadata.of(javaClass).id

    fun jobId(): JobId =
        SkillMetadata.of(javaClass).job

    fun type(): SkillType =
        SkillMetadata.of(javaClass).type

    fun uiSlot(): Int =
        SkillMetadata.of(javaClass).slot

    fun cooldownSeconds(): Int =
        SkillMetadata.of(javaClass).defaultCooldown

    fun triggers(): List<ITrigger?>

    fun icon(): ISkillIcon

    fun executor(): ISkillExecutor

}
