package top.ourisland.creepersiarena.core.game.death;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.ability.CoreAbilities;
import top.ourisland.creepersiarena.api.ability.IAbilityGate;
import top.ourisland.creepersiarena.api.game.death.DeathResult;
import top.ourisland.creepersiarena.core.game.GameManager;
import top.ourisland.creepersiarena.paper.api.Msg;

import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.NonNull;

public final class DeathMessageService {

    private final Logger log;
    private final DeathResolutionRegistry registry;
    private final GameManager gameManager;
    private final IAbilityGate abilities;

    public DeathMessageService(
            @NonNull Logger log,
            @NonNull DeathResolutionRegistry registry,
            @NonNull GameManager gameManager,
            @NonNull IAbilityGate abilities
    ) {
        Objects.requireNonNull(log, "log is marked non-null but is null");
        Objects.requireNonNull(registry, "registry is marked non-null but is null");
        Objects.requireNonNull(gameManager, "gameManager is marked non-null but is null");
        Objects.requireNonNull(abilities, "abilities is marked non-null but is null");
        this.log = log;
        this.registry = registry;
        this.gameManager = gameManager;
        this.abilities = abilities;
    }

    public void broadcast(@NonNull DeathResult result) {
        Objects.requireNonNull(result, "result is marked non-null but is null");
        if (!abilities.isEnabled(CoreAbilities.DEATH_MESSAGES, result.victim(), "death_message")) {
            return;
        }

        Optional<Component> message = buildMessage(result);
        if (message.isEmpty()) {
            return;
        }

        var game = gameManager.active();
        if (game == null) {
            return;
        }

        game.players().stream()
                .map(Bukkit::getPlayer)
                .filter(player -> player != null && player.isOnline())
                .forEach(player -> Msg.send(player, message.get()));
    }

    private Optional<Component> buildMessage(DeathResult result) {
        for (var registered : registry.messageProviders()) {
            try {
                Optional<Component> message = registered.value().buildMessage(result);
                if (message.isPresent()) {
                    return message;
                }
            } catch (Throwable throwable) {
                log.warn(
                        "[Death] message provider failed: owner={} err={}",
                        registered.owner(),
                        throwable.getMessage(),
                        throwable
                );
            }
        }
        return Optional.empty();
    }

}
