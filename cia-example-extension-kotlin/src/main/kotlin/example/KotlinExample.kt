package example

import top.ourisland.creepersiarena.content.dsl.content
import top.ourisland.creepersiarena.extension.api.ExtensionContext
import top.ourisland.creepersiarena.extension.api.ICiaExtension
import top.ourisland.creepersiarena.game.api.*
import java.util.concurrent.CompletableFuture

class KotlinExample : ICiaExtension {

    data class Notice(val count: Long) : GameEffect

    data class Displayed(val count: Long) : GameCommand

    data class Use(val player: PlayerId) : GameCommand

    override fun onLoad(context: ExtensionContext) = context.content {
        effect<Notice> { _, notice ->
            CompletableFuture.completedFuture(Displayed(notice.count))
        }
        mode(
            ExampleMode(
                GameModeId(
                    ContentId(context.namespace(), "sample_mode")
                )
            )
        )
        skill(
            "sample",
            ContentId(Namespace("core"), "use"),
            GameTicks(20),
            ::Use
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
                if (input.command is KotlinExample.Use) {
                    Transition(
                        State(state.count + 1),
                        listOf(KotlinExample.Notice(state.count + 1)),
                        true
                    )
                } else {
                    Transition(state, emptyList(), false)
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
