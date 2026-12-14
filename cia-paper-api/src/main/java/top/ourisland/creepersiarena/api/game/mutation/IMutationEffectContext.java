package top.ourisland.creepersiarena.api.game.mutation;

import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import top.ourisland.creepersiarena.game.api.Creation;

import java.util.Collection;

/**
 * Runtime services exposed to mutation effects without coupling effects to core internals.
 */
public interface IMutationEffectContext {

    Logger logger();

    default @Nullable World world() {
        return null;
    }

    default @Nullable Creation game() {
        return null;
    }

    MutationClockMode clockMode();

    Collection<Player> targets(MutationTargetScope scope);

}
