package top.ourisland.creepersiarena.core.identity;

import top.ourisland.creepersiarena.api.identity.CiaResourceId;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.jspecify.annotations.NonNull;

/**
 * Generic registry enforcing namespace ownership, duplicate rejection, and atomic initialized
 * registration.
 */
public final class OwnedRegistry<K extends CiaResourceId, V> {

    private final NamespaceRegistry namespaces;
    private final Map<K, RegisteredComponent<K, V>> entries = new LinkedHashMap<>();
    private final Map<K, RegisteredComponent<K, V>> initializing = new LinkedHashMap<>();

    public OwnedRegistry(
            @NonNull NamespaceRegistry namespaces
    ) {
        Objects.requireNonNull(namespaces, "namespaces is marked non-null but is null");
        this.namespaces = namespaces;
    }

    public void register(
            RegistrationOwner owner,
            K id,
            V value
    ) {
        registerInitialized(
                owner, id, value, _ -> {
                }
        );
    }

    /**
     * Validates ownership and duplicate availability before initializing the value, then commits
     * the registration only when initialization succeeds.
     */
    public void registerInitialized(
            @NonNull RegistrationOwner owner,
            @NonNull K id,
            @NonNull V value,
            @NonNull Consumer<? super V> initializer
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(id, "id is marked non-null but is null");
        Objects.requireNonNull(value, "value is marked non-null but is null");
        Objects.requireNonNull(initializer, "initializer is marked non-null but is null");
        registerAllInitialized(
                owner,
                List.of(new Registration<>(id, value)),
                initializer
        );
    }

    /**
     * Atomically registers a batch after validating every id. The registry monitor is held for the
     * complete operation, so another thread cannot claim an id between validation and commit. No
     * entry is committed unless every initializer completes successfully.
     */
    public synchronized void registerAllInitialized(
            @NonNull RegistrationOwner owner,
            @NonNull Collection<Registration<K, V>> registrations,
            @NonNull Consumer<? super V> initializer
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(registrations, "registrations is marked non-null but is null");
        Objects.requireNonNull(initializer, "initializer is marked non-null but is null");
        ensureNoInitializationInProgress("start another registration batch");

        var requested = List.copyOf(registrations);
        var proposed = validateRequested(owner, requested);

        initializing.putAll(proposed);
        try {
            requested.forEach(registration -> initializer.accept(registration.value()));
            entries.putAll(proposed);
        } finally {
            proposed.keySet().forEach(initializing::remove);
        }
    }

    private void ensureNoInitializationInProgress(String operation) {
        if (!initializing.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot " + operation + " while registrations are being initialized: "
                            + initializing.keySet().stream()
                            .map(CiaResourceId::asString)
                            .toList()
            );
        }
    }

    private LinkedHashMap<K, RegisteredComponent<K, V>> validateRequested(
            RegistrationOwner owner,
            List<Registration<K, V>> requested
    ) {
        LinkedHashMap<K, RegisteredComponent<K, V>> proposed = new LinkedHashMap<>();
        for (var registration : requested) {
            namespaces.requireOwnership(owner, registration.id().namespace());
            var candidate = new RegisteredComponent<>(
                    owner,
                    registration.id(),
                    registration.value()
            );
            var duplicate = proposed.putIfAbsent(registration.id(), candidate);
            if (duplicate != null) {
                throw duplicate(registration.id(), duplicate, candidate);
            }

            var existing = claimed(registration.id());
            if (existing != null) {
                throw duplicate(registration.id(), existing, candidate);
            }
        }
        return proposed;
    }

    private DuplicateRegistrationException duplicate(
            K id,
            RegisteredComponent<K, V> existing,
            RegisteredComponent<K, V> candidate
    ) {
        return new DuplicateRegistrationException(
                id.asString(),
                existing.owner(),
                existing.value(),
                candidate.owner(),
                candidate.value()
        );
    }

    private RegisteredComponent<K, V> claimed(K id) {
        var existing = entries.get(id);
        return existing != null
                ? existing
                : initializing.get(id);
    }

    /**
     * Validates a registration batch without mutating the registry.
     */
    public synchronized void validateAll(
            @NonNull RegistrationOwner owner,
            @NonNull Collection<Registration<K, V>> registrations
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(registrations, "registrations is marked non-null but is null");
        ensureNoInitializationInProgress("validate another registration batch");
        validateRequested(owner, List.copyOf(registrations));
    }

    public void registerAll(
            @NonNull RegistrationOwner owner,
            @NonNull Collection<Registration<K, V>> registrations
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(registrations, "registrations is marked non-null but is null");
        registerAllInitialized(
                owner, registrations, _ -> {
                }
        );
    }

    public synchronized void replaceOwner(
            @NonNull RegistrationOwner owner,
            @NonNull Collection<Registration<K, V>> replacements
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(replacements, "replacements is marked non-null but is null");
        ensureNoInitializationInProgress("replace an owner snapshot");

        LinkedHashMap<K, RegisteredComponent<K, V>> proposed = new LinkedHashMap<>();
        for (var replacement : replacements) {
            namespaces.requireOwnership(owner, replacement.id().namespace());
            var candidate = new RegisteredComponent<>(owner, replacement.id(), replacement.value());
            var duplicate = proposed.putIfAbsent(replacement.id(), candidate);
            if (duplicate != null) {
                throw duplicate(replacement.id(), duplicate, candidate);
            }
            var existing = entries.get(replacement.id());
            if (existing != null && existing.owner() != owner) {
                throw duplicate(replacement.id(), existing, candidate);
            }
        }

        var next = entries.entrySet().stream()
                .filter(entry -> entry.getValue().owner() != owner)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> b,
                        LinkedHashMap::new
                ));
        next.putAll(proposed);
        entries.clear();
        entries.putAll(next);
    }

    public synchronized void replaceAllValidated(
            @NonNull Collection<RegisteredComponent<K, V>> replacements
    ) {
        Objects.requireNonNull(replacements, "replacements is marked non-null but is null");
        ensureNoInitializationInProgress("replace the registry snapshot");

        LinkedHashMap<K, RegisteredComponent<K, V>> proposed = new LinkedHashMap<>();
        for (var replacement : replacements) {
            namespaces.requireOwnership(replacement.owner(), replacement.id().namespace());
            var duplicate = proposed.putIfAbsent(replacement.id(), replacement);
            if (duplicate != null) {
                throw duplicate(replacement.id(), duplicate, replacement);
            }
        }
        entries.clear();
        entries.putAll(proposed);
    }

    public synchronized RegisteredComponent<K, V> get(K id) {
        return entries.get(id);
    }

    public synchronized List<RegisteredComponent<K, V>> entries() {
        return List.copyOf(entries.values());
    }

    public synchronized Collection<V> values() {
        return entries.values().stream()
                .map(RegisteredComponent::value)
                .toList();
    }

    public synchronized void clear() {
        ensureNoInitializationInProgress("clear the registry");
        entries.clear();
    }

    public synchronized void clearOwner(RegistrationOwner owner) {
        ensureNoInitializationInProgress("clear an owner");
        entries.entrySet()
                .removeIf(entry -> entry.getValue().owner() == owner);
    }

    public record Registration<K, V>(
            @NonNull K id,
            @NonNull V value
    ) {

        public Registration {
            Objects.requireNonNull(id, "id is marked non-null but is null");
            Objects.requireNonNull(value, "value is marked non-null but is null");
        }

    }

}
