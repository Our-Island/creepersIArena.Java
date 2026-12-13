package top.ourisland.creepersiarena.extension.api

import top.ourisland.creepersiarena.game.api.*
import java.io.InputStream
import java.nio.file.Path
import java.util.concurrent.CompletionStage
import java.util.function.Consumer

@JvmRecord
data class ExtensionId(val value: String)

enum class LoadOrder {

    EARLY,
    NORMAL,
    LATE

}

class Descriptor(
    val id: ExtensionId,
    val namespace: Namespace,
    val name: String,
    val version: String,
    val mainClass: String,
    val apiVersion: Int,
    val ciaVersion: String,
    val order: LoadOrder,
    authors: List<String>,
    required: List<ExtensionId>,
    optional: List<ExtensionId>,
) {

    val authors: List<String> = java.util.List.copyOf(authors)
    val required: List<ExtensionId> = java.util.List.copyOf(required)
    val optional: List<ExtensionId> = java.util.List.copyOf(optional)

}

fun interface SkillExecutor {

    fun command(player: PlayerId): GameCommand

}

@JvmRecord
data class SkillDefinition(
    val id: ContentId,
    val trigger: ContentId,
    val cooldown: GameTicks,
    val executor: SkillExecutor,
    val job: ContentId?
)

fun interface EffectHandler<E : GameEffect> {

    /** Complete the stage when all owned work has stopped. A null result ends the effect. */
    fun execute(id: EffectId, effect: E): CompletionStage<GameCommand?>

}

class EffectBinding<E : GameEffect>(
    val type: Class<E>,
    private val handler: EffectHandler<E>,
) {

    fun execute(id: EffectId, effect: GameEffect): CompletionStage<GameCommand?> =
        handler.execute(id, type.cast(effect))

}

class ExtensionDefinition @JvmOverloads constructor(
    modes: List<GameModeDefinition<*>>,
    skills: List<SkillDefinition>,
    effects: List<EffectBinding<*>> = emptyList(),
    requiredEffects: List<Class<out GameEffect>> = emptyList(),
    jobs: List<JobDefinition> = emptyList(),
    resources: List<String> = emptyList(),
    settings: List<IntegerSetting> = emptyList(),
) {

    val modes: List<GameModeDefinition<*>> = java.util.List.copyOf(modes)
    val skills: List<SkillDefinition> = java.util.List.copyOf(skills)
    val effects: List<EffectBinding<*>> = java.util.List.copyOf(effects)
    val requiredEffects: List<Class<out GameEffect>> = java.util.List.copyOf(requiredEffects)
    val jobs: List<JobDefinition> = java.util.List.copyOf(jobs)
    val resources: List<String> = java.util.List.copyOf(resources)
    val settings: List<IntegerSetting> = java.util.List.copyOf(settings)

}

interface ExtensionTask {

    /** Complete only after all work has stopped, including cancellation cleanup. */
    fun start(): CompletionStage<Void>

    fun cancel()

}

interface ExtensionContext {

    fun owner(): ExtensionId

    fun namespace(): Namespace

    fun descriptor(): Descriptor

    fun dataFolder(): Path

    /** The caller closes the returned stream before unloading the extension. */
    fun openResource(path: String): InputStream?

    fun <T : Any> service(type: Class<T>): T?

    fun <T : Any> provide(type: Class<T>, service: T)

    fun <T : Any> listen(type: Class<T>, listener: Consumer<T>)

    fun task(task: ExtensionTask)

    fun own(resource: AutoCloseable)

}

interface ICiaExtension {

    fun onLoad(context: ExtensionContext): ExtensionDefinition

    fun onEnable(context: ExtensionContext)

    fun onDisable(context: ExtensionContext)

}
