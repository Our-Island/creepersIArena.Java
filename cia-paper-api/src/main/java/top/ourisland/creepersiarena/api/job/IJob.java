package top.ourisland.creepersiarena.api.job;

import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;
import top.ourisland.creepersiarena.api.game.team.TeamId;
import top.ourisland.creepersiarena.api.metadata.JobMetadata;

public interface IJob {

    /**
     * Returns the stable namespaced id of the job.
     * <p>
     * The id is resolved from the attached job annotation and acts as the public registry identity for selection,
     * configuration, skill ownership and language-key derivation.
     *
     * @return registry id resolved from job metadata
     */
    default JobId id() {
        return JobMetadata.of(getClass()).id();
    }

    /**
     * Returns whether the job should be enabled by default before configuration overrides are applied.
     *
     * @return annotation-declared default enabled state
     */
    default boolean enabled() {
        return JobMetadata.of(getClass()).enabledByDefault();
    }

    /**
     * Builds the item shown while selecting the job in lobby UI.
     * <p>
     * This item is a preview/selection icon rather than the actual combat kit. It should communicate the identity of
     * the job clearly through material, display name and lore.
     *
     * @return preview item representing the job in selection interfaces
     */
    ItemStack display();

    /** Returns boots through helmet in Bukkit order, using the default colours for a null team. */
    ItemStack[] armorTemplate(@Nullable TeamId team);

    /** Returns nine base slots before skill icons are applied. Empty slots contain null. */
    default ItemStack[] hotbarTemplate(@Nullable TeamId team) {
        return new ItemStack[9];
    }

}
