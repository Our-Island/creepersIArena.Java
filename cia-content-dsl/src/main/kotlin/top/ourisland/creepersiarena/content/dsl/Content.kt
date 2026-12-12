package top.ourisland.creepersiarena.content.dsl

import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.SkillDefinition
import top.ourisland.creepersiarena.extension.api.SkillExecutor
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.GameModeDefinition
import top.ourisland.creepersiarena.game.api.GameTicks
import top.ourisland.creepersiarena.game.api.Namespace

@DslMarker
annotation class ContentDsl

@ContentDsl
class ContentBuilder internal constructor(
    private val namespace: Namespace
) {

    private val skills = mutableListOf<SkillDefinition>()
    private val modes = mutableListOf<GameModeDefinition<*>>()

    fun skill(
        path: String,
        trigger: ContentId,
        cooldown: GameTicks,
        executor: SkillExecutor
    ) {
        skills += SkillDefinition(ContentId(namespace, path), trigger, cooldown, executor)
    }

    fun mode(definition: GameModeDefinition<*>) {
        modes += definition
    }

    internal fun build() =
        ExtensionDefinition(modes, skills)

}

fun ExtensionContext.content(block: ContentBuilder.() -> Unit): ExtensionDefinition =
    ContentBuilder(namespace()).apply(block).build()
