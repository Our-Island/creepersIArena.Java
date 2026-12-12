package top.ourisland.creepersiarena.extension.api

import top.ourisland.creepersiarena.game.api.*
import java.util.concurrent.CompletionStage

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
) {

    val modes: List<GameModeDefinition<*>> = java.util.List.copyOf(modes)
    val skills: List<SkillDefinition> = java.util.List.copyOf(skills)
    val effects: List<EffectBinding<*>> = java.util.List.copyOf(effects)

}

interface ExtensionContext {

    fun owner(): ExtensionId

    fun namespace(): Namespace

    fun descriptor(): Descriptor

    fun <T : Any> service(type: Class<T>): T?

    fun own(resource: AutoCloseable)

}

interface ICiaExtension {

    fun onLoad(context: ExtensionContext): ExtensionDefinition

    fun onEnable(context: ExtensionContext)

    fun onDisable(context: ExtensionContext)

}
