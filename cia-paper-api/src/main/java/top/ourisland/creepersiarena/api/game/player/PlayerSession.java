package top.ourisland.creepersiarena.api.game.player;

import org.bukkit.entity.Player;
import top.ourisland.creepersiarena.api.game.team.TeamId;
import top.ourisland.creepersiarena.api.identity.ExtensionSessionData;
import top.ourisland.creepersiarena.api.identity.SessionDataKey;
import top.ourisland.creepersiarena.api.job.JobId;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class PlayerSession {

    private final UUID playerId;
    private final Map<SessionDataKey<?>, Object> modeData = new HashMap<>();
    private PlayerState state = PlayerState.HUB;
    private JobId selectedJob;
    private TeamId selectedTeam;
    private int lobbyJobPage;
    private int respawnSecondsRemaining;

    public PlayerSession(@NonNull Player player) {
        this.playerId = player.getUniqueId();
    }

    public <T> T getOrDefault(SessionDataKey<T> key, T defaultValue) {
        T value = get(key);
        return value == null
                ? defaultValue
                : value;
    }

    public <T> @Nullable T get(
            @NonNull SessionDataKey<T> key
    ) {
        Objects.requireNonNull(key, "key is marked non-null but is null");
        var value = modeData.get(key);
        if (value == null) {
            return null;
        }

        if (!key.type().isInstance(value)) {
            throw new IllegalStateException("Session data %s contains %s, expected %s".formatted(
                    key.asString(),
                    value.getClass().getName(),
                    key.type().getName()
            ));
        }
        return key.type().cast(value);
    }

    public <T> void set(
            @NonNull SessionDataKey<T> key,
            @Nullable T value
    ) {
        Objects.requireNonNull(key, "key is marked non-null but is null");
        if (value == null) {
            modeData.remove(key);
            return;
        }
        if (!key.type().isInstance(value)) {
            throw new IllegalArgumentException("Value for %s must be %s".formatted(
                    key.asString(),
                    key.type().getName()
            ));
        }
        modeData.put(key, value);
    }

    public void remove(@NonNull SessionDataKey<?> key) {
        Objects.requireNonNull(key, "key is marked non-null but is null");
        modeData.remove(key);
    }

    public void clear(@NonNull ExtensionSessionData scope) {
        Objects.requireNonNull(scope, "scope is marked non-null but is null");
        modeData.keySet().removeIf(scope::owns);
    }

    public UUID playerId() {
        return playerId;
    }

    public Map<SessionDataKey<?>, Object> modeData() {
        return modeData;
    }

    public PlayerState state() {
        return state;
    }

    public JobId selectedJob() {
        return selectedJob;
    }

    public TeamId selectedTeam() {
        return selectedTeam;
    }

    public int lobbyJobPage() {
        return lobbyJobPage;
    }

    public int respawnSecondsRemaining() {
        return respawnSecondsRemaining;
    }

    public PlayerSession state(PlayerState state) {
        this.state = state;
        return this;
    }

    public PlayerSession selectedJob(JobId selectedJob) {
        this.selectedJob = selectedJob;
        return this;
    }

    public PlayerSession selectedTeam(TeamId selectedTeam) {
        this.selectedTeam = selectedTeam;
        return this;
    }

    public PlayerSession lobbyJobPage(int lobbyJobPage) {
        this.lobbyJobPage = lobbyJobPage;
        return this;
    }

    public PlayerSession respawnSecondsRemaining(int respawnSecondsRemaining) {
        this.respawnSecondsRemaining = respawnSecondsRemaining;
        return this;
    }

    @Override
    public int hashCode() {
        int result = 59 + lobbyJobPage;
        result = 59 * result + respawnSecondsRemaining;
        result = 59 * result + (
                playerId == null
                        ? 43
                        : playerId.hashCode()
        );
        result = 59 * result + modeData.hashCode();
        result = 59 * result + (
                state == null
                        ? 43
                        : state.hashCode()
        );
        result = 59 * result + (
                selectedJob == null
                        ? 43
                        : selectedJob.hashCode()
        );
        return 59 * result + (
                selectedTeam == null
                        ? 43
                        : selectedTeam.hashCode()
        );
    }

    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof PlayerSession session && lobbyJobPage == session.lobbyJobPage
                && respawnSecondsRemaining == session.respawnSecondsRemaining
                && Objects.equals(playerId, session.playerId)
                && modeData.equals(session.modeData)
                && state == session.state
                && Objects.equals(selectedJob, session.selectedJob)
                && Objects.equals(selectedTeam, session.selectedTeam);
    }

    @Override
    public String toString() {
        return "PlayerSession(playerId=" + playerId
                + ", modeData=" + modeData
                + ", state=" + state
                + ", selectedJob=" + selectedJob
                + ", selectedTeam=" + selectedTeam
                + ", lobbyJobPage=" + lobbyJobPage
                + ", respawnSecondsRemaining=" + respawnSecondsRemaining + ")";
    }

}
