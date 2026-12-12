package top.ourisland.creepersiarena.content.dsl

import top.ourisland.creepersiarena.extension.api.EffectBinding
import top.ourisland.creepersiarena.extension.api.EffectHandler
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition
import top.ourisland.creepersiarena.extension.api.SkillDefinition
import top.ourisland.creepersiarena.extension.api.SkillExecutor
import top.ourisland.creepersiarena.game.api.ContentId
import top.ourisland.creepersiarena.game.api.GameEffect
import top.ourisland.creepersiarena.game.api.GameModeDefinition
import top.ourisland.creepersiarena.game.api.GameTicks
import top.ourisland.creepersiarena.game.api.Namespace

@DslMarker
annotation class ContentDsl

@ContentDsl
class ContentBuilder internal constructor(
    private val namespace: Namespace
) {

    private val effects = mutableListOf<EffectBinding<*>>()
    private val skills = mutableListOf<SkillDefinition>()
    private val modes = mutableListOf<GameModeDefinition<*>>()

    inline fun <reified E : GameEffect> effect(handler: EffectHandler<E>) =
        effect(E::class.java, handler)

    @PublishedApi
    internal fun <E : GameEffect> effect(type: Class<E>, handler: EffectHandler<E>) {
        effects += EffectBinding(type, handler)
    }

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
        ExtensionDefinition(modes, skills, effects)

}

fun ExtensionContext.content(block: ContentBuilder.() -> Unit): ExtensionDefinition =
    ContentBuilder(namespace()).apply(block).build()
