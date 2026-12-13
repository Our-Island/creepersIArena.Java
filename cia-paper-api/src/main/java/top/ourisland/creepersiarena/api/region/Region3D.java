package top.ourisland.creepersiarena.api.region;

import org.bukkit.World;

import java.util.Objects;
import org.jspecify.annotations.NonNull;

public record Region3D(
        World world,
        Bounds3D bounds
) implements IRegion<Bounds3D> {

    public Region3D(
            @NonNull World world,
            @NonNull Bounds3D bounds
    ) {
        Objects.requireNonNull(world, "world is marked non-null but is null");
        Objects.requireNonNull(bounds, "bounds is marked non-null but is null");
        this.world = world;
        this.bounds = bounds;
    }

}
