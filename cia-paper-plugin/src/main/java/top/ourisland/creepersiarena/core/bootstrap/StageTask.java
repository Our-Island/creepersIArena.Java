package top.ourisland.creepersiarena.core.bootstrap;

import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Describes a unit of work for a single bootstrap stage (install/start/stop/reload).
 *
 * <p>The bootstrapper is responsible for:
 * <ul>
 *   <li>Printing the beginning message (if present).</li>
 *   <li>Executing {@link #action()}.</li>
 *   <li>Printing the end message (if present).</li>
 * </ul>
 *
 * <p>A {@code null} {@link StageTask} returned by a {@link IBootstrapModule} stage method indicates that
 * the stage is skipped and no stage logs should be printed for that module.</p>
 *
 * @param beginMessage Optional begin message printed before executing {@link #action}.
 * @param action       The actual business action to run for this stage.
 * @param endMessage   Optional end message printed after executing {@link #action}.
 */
public record StageTask(
        String beginMessage,
        Runnable action,
        String endMessage
) {

    private StageTask(
            @NonNull Runnable action,
            @Nullable String beginMessage,
            @Nullable String endMessage
    ) {
        Objects.requireNonNull(action, "action is marked non-null but is null");
        this(beginMessage, action, endMessage);
    }

    /**
     * Creates a new stage task.
     *
     * @param action       the action to execute (required)
     * @param beginMessage optional begin message (nullable/blank allowed)
     * @param endMessage   optional end message (nullable/blank allowed)
     *
     * @return a new
     */
    public static StageTask of(
            @NonNull Runnable action,
            @Nullable String beginMessage,
            @Nullable String endMessage
    ) {
        return new StageTask(action, beginMessage, endMessage);
    }

}
