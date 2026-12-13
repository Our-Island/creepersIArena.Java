package top.ourisland.creepersiarena.core.game.death;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.api.ability.CoreAbilities;
import top.ourisland.creepersiarena.api.ability.IAbilityGate;
import top.ourisland.creepersiarena.api.game.death.DeathResult;
import top.ourisland.creepersiarena.paper.api.ActiveGameView;
import top.ourisland.creepersiarena.paper.api.Msg;

import java.util.Optional;
import org.jspecify.annotations.NonNull;

import static java.util.Objects.requireNonNull;

public final class DeathMessageService {

    private final Logger log;
    private final DeathResolutionRegistry registry;
    private final ActiveGameView games;
    private final IAbilityGate abilities;

    public DeathMessageService(
            @NonNull Logger log,
            @NonNull DeathResolutionRegistry registry,
            @NonNull ActiveGameView games,
            @NonNull IAbilityGate abilities
    ) {
        requireNonNull(log, "log is marked non-null but is null");
        requireNonNull(registry, "registry is marked non-null but is null");
        requireNonNull(games, "games is marked non-null but is null");
        requireNonNull(abilities, "abilities is marked non-null but is null");
        this.log = log;
        this.registry = registry;
        this.games = games;
        this.abilities = abilities;
    }

    public void broadcast(@NonNull DeathResult result) {
        requireNonNull(result, "result is marked non-null but is null");
        if (!abilities.isEnabled(CoreAbilities.DEATH_MESSAGES, result.victim(), "death_message")) {
            return;
        }

        var message = buildMessage(result);
        if (message.isEmpty()) {
            return;
        }

        var game = games.active();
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
                var message = registered.value().buildMessage(result);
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
