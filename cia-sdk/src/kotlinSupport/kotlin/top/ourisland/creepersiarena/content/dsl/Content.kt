package top.ourisland.creepersiarena.content.dsl

import top.ourisland.creepersiarena.extension.api.*
import top.ourisland.creepersiarena.game.api.*

@DslMarker
annotation class ContentDsl

@ContentDsl
class ContentBuilder internal constructor(
    private val namespace: Namespace
) {

    private val effects = mutableListOf<EffectBinding<*>>()
    private val skills = mutableListOf<SkillDefinition>()
    private val modes = mutableListOf<GameModeDefinition<*>>()

    private val required = mutableListOf<Class<out GameEffect>>()
    private val jobs = mutableListOf<JobDefinition>()
    private val resources = mutableListOf<String>()
    private val settings = mutableListOf<IntegerSetting>()

    inline fun <reified E : GameEffect> requiresEffect() =
        requiresEffect(E::class.java)

    @PublishedApi
    internal fun requiresEffect(type: Class<out GameEffect>) {
        required += type
    }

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
        job: ContentId? = null,
        executor: SkillExecutor
    ) {
        skills += SkillDefinition(
            ContentId(namespace, path),
            trigger,
            cooldown,
            executor,
            job
        )
    }

    fun job(
        path: String,
        skills: List<SkillSlot>,
        equipment: List<ItemTemplate> = emptyList(),
        modes: List<GameModeId> = emptyList()
    ) {
        jobs += JobDefinition(
            ContentId(namespace, path),
            skills,
            equipment,
            modes
        )
    }

    fun resource(path: String) {
        resources += path
    }

    fun setting(
        key: String,
        range: IntRange,
        defaultValue: Int
    ) {
        settings += IntegerSetting(
            key,
            range.first,
            range.last,
            defaultValue
        )
    }

    fun mode(definition: GameModeDefinition<*>) {
        modes += definition
    }

    internal fun build() =
        ExtensionDefinition(
            modes = modes,
            skills = skills,
            effects = effects,
            requiredEffects = required,
            jobs = jobs,
            resources = resources,
            settings = settings
        )

}

fun ExtensionContext.content(block: ContentBuilder.() -> Unit): ExtensionDefinition =
    ContentBuilder(namespace()).apply(block).build()
