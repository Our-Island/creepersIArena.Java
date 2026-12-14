package top.ourisland.creepersiarena.core.bootstrap.module;

import top.ourisland.creepersiarena.api.ability.IAbilityGate;
import top.ourisland.creepersiarena.api.ability.IAbilityRegistry;
import top.ourisland.creepersiarena.api.game.mutation.IMutationRegistry;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.ListenerBinder;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.game.mutation.MutationListener;
import top.ourisland.creepersiarena.core.game.mutation.MutationRegistry;
import top.ourisland.creepersiarena.core.game.mutation.MutationResetReason;
import top.ourisland.creepersiarena.core.game.mutation.MutationService;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority;
import top.ourisland.creepersiarena.core.game.SessionRoster;
import top.ourisland.creepersiarena.core.game.arena.ArenaManager;
import top.ourisland.creepersiarena.game.api.ParticipantSnapshot;
import top.ourisland.creepersiarena.paper.api.PaperTasks;
import top.ourisland.creepersiarena.paper.api.Task;

@CiaBootstrapModule(
        name = "mutation",
        order = 1120
)
public final class MutationModule implements IBootstrapModule {

    @Override
    public String name() {
        return "mutation";
    }

    @Override
    public StageTask install(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var gate = rt.requireService(IAbilityGate.class);
                    var registry = new MutationRegistry(
                            rt.log(),
                            gate,
                            rt.requireService(NamespaceRegistry.class)
                    );
                    var players = rt.requireService(SessionRoster.class);
                    var service = new MutationService(
                            rt.log(),
                            () -> {
                                var session = players.active();
                                return session == null ? null : session.getContext();
                            },
                            () -> {
                                var session = players.active();
                                return session != null && session.snapshot() instanceof ParticipantSnapshot roster
                                        ? roster : null;
                            },
                            id -> {
                                var arena = rt.requireService(ArenaManager.class).getArena(id);
                                return arena == null ? null : arena.world();
                            },
                            gate,
                            registry
                    );
                    rt.putService(MutationRegistry.class, registry);
                    rt.putService(MutationService.class, service);
                    rt.putService(
                            IMutationRegistry.class,
                            registry
                    );
                    rt.requireService(IAbilityRegistry.class)
                            .registerAbility(RegistrationOwnerAuthority.core(), service);
                }, "Loading mutation runtime...", "Mutation runtime loaded."
        );
    }

    @Override
    public StageTask start(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = rt.requireService(MutationService.class);
                    Task task = PaperTasks.of(rt.plugin()).repeatTicks(1L, 1L, service::tick);
                    rt.trackTask(task);
                }, "Starting mutation tick...", "Mutation tick started."
        );
    }

    @Override
    public StageTask stop(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = rt.getService(MutationService.class);
                    if (service != null) {
                        service.reset(MutationResetReason.PLUGIN_STOP);
                    }
                }, "Stopping mutation tick...", "Mutation tick stopped."
        );
    }

    @Override
    public StageTask reload(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = rt.requireService(MutationService.class);
                    service.reset(MutationResetReason.RELOAD);
                    service.reloadConfig();
                }, "Reloading mutation runtime...", "Mutation runtime reloaded."
        );
    }

    @Override
    public boolean registerListeners(ListenerBinder binder) {
        var rt = binder.rt();
        binder.register(
                "MutationListener", () -> new MutationListener(
                        rt.requireService(MutationService.class)
                )
        );
        return true;
    }

}
