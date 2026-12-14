package top.ourisland.creepersiarena.api.skill.runtime

import top.ourisland.creepersiarena.api.skill.SkillId
import java.util.*

interface ISkillStateStore {

    fun cooldownEndsAtTick(
        playerId: UUID,
        skillId: SkillId,
        endTick: Long
    )

    fun cooldownEndsAtTick(
        playerId: UUID,
        skillId: SkillId
    ): Long

    fun isCoolingDown(
        playerId: UUID,
        skillId: SkillId,
        nowTick: Long
    ): Boolean =
        cooldownRemainingTicks(playerId, skillId, nowTick) > 0

    fun cooldownRemainingTicks(
        playerId: UUID,
        skillId: SkillId,
        nowTick: Long
    ): Long =
        (cooldownEndsAtTick(playerId, skillId) - nowTick).coerceAtLeast(0)

}
