package top.ourisland.creepersiarena.extension.api

import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.GameModeId

@JvmRecord
data class SkillSlot(
    val skill: ContentId,
    val slot: Int
)

@JvmRecord
data class ItemTemplate(
    val key: String,
    val amount: Int,
    val slot: Int
)

class JobDefinition(
    val id: ContentId,
    skills: List<SkillSlot>,
    equipment: List<ItemTemplate>,
    modes: List<GameModeId>
) {

    val skills: List<SkillSlot> = java.util.List.copyOf(skills)
    val equipment: List<ItemTemplate> = java.util.List.copyOf(equipment)
    val modes: List<GameModeId> = java.util.List.copyOf(modes)

}

@JvmRecord
data class IntegerSetting(
    val key: String,
    val minimum: Int,
    val maximum: Int,
    val defaultValue: Int
)
