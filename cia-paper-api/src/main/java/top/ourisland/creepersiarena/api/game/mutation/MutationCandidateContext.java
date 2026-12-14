package top.ourisland.creepersiarena.api.game.mutation;

import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import top.ourisland.creepersiarena.game.api.Creation;
import top.ourisland.creepersiarena.game.api.ArenaId;
import top.ourisland.creepersiarena.game.api.GameModeId;

import java.util.Collection;
import java.util.List;

/**
 * Facts used by the mutation engine before selecting an effect.
 */
public record MutationCandidateContext(
        @Nullable Creation game,
        @Nullable GameModeId modeId,
        @Nullable ArenaId arenaId,
        int idleTicks,
        Collection<Player> activeTargets
) {

    public MutationCandidateContext {
        activeTargets = activeTargets == null
                ? List.of()
                : List.copyOf(activeTargets);
    }

}
