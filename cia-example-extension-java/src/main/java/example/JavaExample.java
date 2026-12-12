package example;

import top.ourisland.creepersiarena.extension.api.EffectBinding;
import top.ourisland.creepersiarena.extension.api.ExtensionContext;
import top.ourisland.creepersiarena.extension.api.ExtensionDefinition;
import top.ourisland.creepersiarena.extension.api.ICiaExtension;
import top.ourisland.creepersiarena.extension.api.SkillDefinition;
import top.ourisland.creepersiarena.game.api.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class JavaExample implements ICiaExtension {

    public ExtensionDefinition onLoad(ExtensionContext context) {
        var skill = new SkillDefinition(
                new ContentId(context.namespace(), "sample"),
                new ContentId(new Namespace("core"), "use"),
                new GameTicks(20),
                Use::new
        );
        var mode = new Mode(new GameModeId(new ContentId(context.namespace(), "sample_mode")));
        var binding = new EffectBinding<>(
                Notice.class,
                (id, notice) -> CompletableFuture.completedFuture(new Displayed(notice.count()))
        );
        return new ExtensionDefinition(List.of(mode), List.of(skill), List.of(binding));
    }

    public void onEnable(ExtensionContext context) {
    }

    public void onDisable(ExtensionContext context) {
    }

    record Notice(long count) implements GameEffect {

    }

    record Displayed(long count) implements GameCommand {

    }

    record Use(PlayerId player) implements GameCommand {

    }

    record State(long count) implements GameState {

    }

    record Snapshot(
            GameSessionId session,
            long revision,
            PhaseInstanceId phase,
            long count
    ) implements GameSnapshot {

    }

    record Mode(GameModeId id) implements GameModeDefinition<State> {

        public GameSessionLogic<State> createSession(Creation context) {
            var phase = new PhaseInstanceId(context.session().value());
            return new GameSessionLogic<>() {
                public State initialState() {
                    return new State(0);
                }

                public Transition<State> reduce(State state, Envelope input) {
                    boolean accepted = input.command() instanceof Use;
                    return new Transition<>(
                            accepted
                                    ? new State(state.count() + 1)
                                    : state,
                            accepted ? List.of(new Notice(state.count() + 1)) : List.of(),
                            accepted
                    );
                }

                public Snapshot snapshot(State state, long revision) {
                    return new Snapshot(context.session(), revision, phase, state.count());
                }
            };
        }

    }

}
