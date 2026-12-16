package top.ourisland.creepersiarena.core.job.skill.runtime

import top.ourisland.creepersiarena.api.skill.SkillId
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import java.util.*
import java.util.concurrent.ConcurrentHashMap

class InMemorySkillStateStore : ISkillStateStore {

    private val cooldowns = ConcurrentHashMap<UUID, ConcurrentHashMap<SkillId, Long>>()

    override fun cooldownEndsAtTick(playerId: UUID, skillId: SkillId, endTick: Long) {
        cooldowns.computeIfAbsent(playerId) { ConcurrentHashMap() }[skillId] = endTick
    }

    override fun cooldownEndsAtTick(playerId: UUID, skillId: SkillId) =
        cooldowns[playerId]?.get(skillId) ?: 0L

}
