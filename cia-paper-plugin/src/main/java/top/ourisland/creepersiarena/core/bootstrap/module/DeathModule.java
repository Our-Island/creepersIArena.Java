package top.ourisland.creepersiarena.core.bootstrap.module;

import top.ourisland.creepersiarena.api.ability.IAbilityGate;
import top.ourisland.creepersiarena.api.game.death.IDeathResolutionRegistry;
import top.ourisland.creepersiarena.core.bootstrap.BootstrapRuntime;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.bootstrap.StageTask;
import top.ourisland.creepersiarena.core.bootstrap.annotation.CiaBootstrapModule;
import top.ourisland.creepersiarena.core.database.JdbcDatabaseService;
import top.ourisland.creepersiarena.core.game.death.*;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.game.runtime.player.PlayerLifecycleManager;
import top.ourisland.creepersiarena.paper.api.AttributionTicks;
import top.ourisland.creepersiarena.paper.api.PaperTasks;

import java.util.Map;

@CiaBootstrapModule(
        name = "death",
        order = 1050
)
public final class DeathModule implements IBootstrapModule {

    @Override
    public String name() {
        return "death";
    }

    @Override
    public StageTask install(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var namespaces = rt.requireService(NamespaceRegistry.class);
                    var registry = new DeathResolutionRegistry(namespaces);
                    var attributionStore = new DamageAttributionStore();
                    var abilities = rt.requireService(IAbilityGate.class);

                    var persistentStats = new PersistentStatsRepository(rt.requireService(
                            JdbcDatabaseService.class));
                    var statsService = new DeathStatsService(
                            rt.requireService(PlayerLifecycleManager.class),
                            abilities,
                            persistentStats
                    );
                    var cleanupService = new DeathCleanupService(
                            rt.log(),
                            registry,
                            abilities
                    );
                    var messageService = new DeathMessageService(
                            rt.log(),
                            registry,
                            rt.requireService(PaperTasks.class),
                            abilities
                    );
                    var resolutionService = new DeathResolutionService(
                            rt.log(),
                            registry,
                            attributionStore,
                            cleanupService,
                            statsService,
                            messageService,
                            namespaces
                    );

                    rt.putService(AttributionTicks.class, attributionStore::currentTick);
                    rt.putAllServices(Map.of(
                            DeathResolutionRegistry.class, registry,
                            IDeathResolutionRegistry.class, registry,
                            DamageAttributionStore.class, attributionStore,
                            PersistentStatsRepository.class, persistentStats,
                            DeathStatsService.class, statsService,
                            DeathCleanupService.class, cleanupService,
                            DeathMessageService.class, messageService,
                            DeathResolutionService.class, resolutionService
                    ));
                }, "Loading death runtime...", "Death runtime loaded."
        );
    }

    @Override
    public StageTask stop(BootstrapRuntime rt) {
        return StageTask.of(
                () -> {
                    var registry = rt.getService(DeathResolutionRegistry.class);
                    if (registry != null) {
                        registry.clear();
                    }

                    var attributions = rt.getService(DamageAttributionStore.class);
                    if (attributions != null) {
                        attributions.clearAll();
                    }

                }, "Stopping death runtime...", "Death runtime stopped."
        );
    }

}
