package example

import top.ourisland.creepersiarena.api.extension.annotation.CiaExtensionInfo
import top.ourisland.creepersiarena.content.dsl.content
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.extension.api.SkillSlot
import top.ourisland.creepersiarena.game.api.*
import java.util.concurrent.CompletableFuture

@CiaExtensionInfo(
    id = "example",
    namespace = "example",
    name = "CIA Example",
    apiVersion = 2,
    authors = ["Our Island"]
)
class KotlinExample : ICiaExtension {

    data class Notice(val count: Long) : GameEffect

    data class Displayed(val count: Long) : GameCommand

    data class Use(val player: PlayerId) : GameCommand

    override fun onLoad(context: ExtensionContext) =
        context.content {
            requiresEffect<Notice>()

            effect<Notice> { _, notice ->
                CompletableFuture.completedFuture(Displayed(notice.count))
            }

            val mode = GameModeId(ContentId(context.namespace(), "sample_mode"))
            mode(ExampleMode(mode))

            val skill = ContentId(context.namespace(), "sample")
            job("counter", listOf(SkillSlot(skill, 0)), modes = listOf(mode))

            skill(
                "sample",
                ContentId(Namespace("core"), "use"),
                GameTicks(20),
                job = ContentId(context.namespace(), "counter"),
                executor = ::Use
            )
        }

    override fun onEnable(context: ExtensionContext) =
        Unit

    override fun onDisable(context: ExtensionContext) =
        Unit

}

class ExampleMode(private val key: GameModeId) : GameModeDefinition<ExampleMode.State> {

    data class State(val count: Long) : GameState

    data class Snapshot(
        val id: GameSessionId,
        val version: Long,
        val stage: PhaseInstanceId,
        val count: Long
    ) : GameSnapshot {

        override fun session() =
            id

        override fun revision() =
            version

        override fun phase() =
            stage

    }

    override fun id() =
        key

    override fun createSession(context: Creation) =
        object : GameSessionLogic<State> {
            private val stage = PhaseInstanceId(context.session.value)

            override fun initialState() =
                State(0)

            override fun reduce(state: State, input: Envelope): Transition<State> =
                when (val command = input.command) {
                    is KotlinExample.Use -> Transition(
                        State(state.count + 1),
                        listOf(KotlinExample.Notice(state.count + 1)),
                        true
                    )

                    is KotlinExample.Displayed ->
                        Transition(state, emptyList(), command.count <= state.count)

                    else -> Transition(state, emptyList(), false)
                }

            override fun snapshot(state: State, revision: Long) =
                Snapshot(
                    context.session,
                    revision,
                    stage,
                    state.count
                )
        }

}
