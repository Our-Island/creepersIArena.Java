package top.ourisland.creepersiarena.core.bootstrap.module;

import top.ourisland.creepersiarena.api.ability.IAbilityGate;
import top.ourisland.creepersiarena.api.ability.IAbilityRegistry;
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore;
import top.ourisland.creepersiarena.api.game.rest.IRestStateService;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.ListenerBinder;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.command.AdminRuntimeState;
import top.ourisland.creepersiarena.core.game.mutation.MutationService;
import top.ourisland.creepersiarena.core.game.regeneration.RegenerationListener;
import top.ourisland.creepersiarena.core.game.regeneration.RegenerationService;
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority;
import top.ourisland.creepersiarena.game.runtime.ScaledTickAccumulator;
import top.ourisland.creepersiarena.paper.api.ActiveGameView;
import top.ourisland.creepersiarena.paper.api.PaperTasks;
import top.ourisland.creepersiarena.paper.api.Task;

import java.util.stream.IntStream;

@CiaBootstrapModule(
        name = "regeneration",
        order = 1150
)
public final class RegenerationModule implements IBootstrapModule {

    @Override
    public String name() {
        return "regeneration";
    }

    @Override
    public StageTask install(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = new RegenerationService(
                            rt.log(),
                            rt.requireService(PlayerSessionStore.class),
                            rt.requireService(ActiveGameView.class),
                            rt.requireService(IAbilityGate.class)
                    );
                    rt.putService(RegenerationService.class, service);
                    rt.putService(IRestStateService.class, service);
                    rt.requireService(IAbilityRegistry.class)
                            .registerAbility(RegistrationOwnerAuthority.core(), service);
                }, "Loading resting regeneration...", "Resting regeneration loaded."
        );
    }

    @Override
    public StageTask start(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = rt.requireService(RegenerationService.class);
                    var scaledClock = new ScaledTickAccumulator();

                    Task task = PaperTasks.of(rt.plugin()).repeatTicks(
                            1L, 1L, () -> {
                                var mutation = rt.getService(MutationService.class);
                                var admin = rt.getService(AdminRuntimeState.class);

                                double mutationScale = mutation == null
                                        ? 1.0D
                                        : mutation.serverTickScale();
                                double regenerationScale = admin == null
                                        ? 1.0D
                                        : admin.regenerationFactor();
                                int maxSteps = mutation == null
                                        ? 1
                                        : mutation.maxLogicalStepsPerRun();
                                int steps = scaledClock.regenerationSteps(
                                        mutationScale,
                                        regenerationScale,
                                        maxSteps
                                );
                                IntStream.range(0, steps).forEach(_ -> service.tick());
                            }
                    );

                    rt.trackTask(task);
                    rt.putService(RegenerationTickHandle.class, new RegenerationTickHandle(task));
                }, "Starting resting regeneration tick...", "Resting regeneration tick started."
        );
    }

    @Override
    public StageTask stop(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = rt.getService(RegenerationService.class);
                    if (service != null) {
                        service.clearAll();
                    }

                    var handle = rt.getService(RegenerationTickHandle.class);
                    if (handle == null) {
                        return;
                    }
                    try {
                        handle.task().close();
                    } catch (Throwable _) {
                    }
                }, "Stopping resting regeneration tick...", "Resting regeneration tick stopped."
        );
    }

    @Override
    public StageTask reload(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var service = rt.requireService(RegenerationService.class);
                    service.reloadConfig();
                }, "Reloading resting regeneration...", "Resting regeneration reloaded."
        );
    }

    @Override
    public boolean registerListeners(ListenerBinder binder) {
        var rt = binder.rt();
        binder.register(
                "RestingRegenerationListener", () -> new RegenerationListener(
                        rt.requireService(RegenerationService.class)
                )
        );
        return true;
    }

    public record RegenerationTickHandle(Task task) {

    }

}
