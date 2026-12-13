package top.ourisland.creepersiarena.api.region;

import org.bukkit.World;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public record Region2D(
        World world,
        Bounds2D bounds
) implements IRegion<Bounds2D> {

    public Region2D(
            @NonNull World world,
            @NonNull Bounds2D bounds
    ) {
        Objects.requireNonNull(world, "world is marked non-null but is null");
        Objects.requireNonNull(bounds, "bounds is marked non-null but is null");
        this.world = world;
        this.bounds = bounds;
    }

}
