package top.ourisland.creepersiarena.core.game.death;

import top.ourisland.creepersiarena.api.game.death.*;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.core.identity.OwnedRegistry;
import top.ourisland.creepersiarena.core.identity.RegisteredComponent;

import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.NonNull;

public final class DeathResolutionRegistry implements IDeathResolutionRegistry {

    private final OwnedRegistry<DeathResolverId, IDeathCauseResolver> resolvers;
    private final OwnedRegistry<DeathMessageProviderId, IDeathMessageProvider> messageProviders;
    private final OwnedRegistry<DeathCleanupParticipantId, IDeathCleanupParticipant> cleanupParticipants;

    public DeathResolutionRegistry(@NonNull NamespaceRegistry namespaces) {
        Objects.requireNonNull(namespaces, "namespaces is marked non-null but is null");
        this.resolvers = new OwnedRegistry<>(namespaces);
        this.messageProviders = new OwnedRegistry<>(namespaces);
        this.cleanupParticipants = new OwnedRegistry<>(namespaces);
    }

    @Override
    public void registerResolver(
            RegistrationOwner owner,
            DeathResolverId id,
            @NonNull IDeathCauseResolver resolver
    ) {
        Objects.requireNonNull(resolver, "resolver is marked non-null but is null");
        resolvers.register(owner, id, resolver);
    }

    @Override
    public void registerMessageProvider(
            RegistrationOwner owner,
            DeathMessageProviderId id,
            @NonNull IDeathMessageProvider provider
    ) {
        Objects.requireNonNull(provider, "provider is marked non-null but is null");
        messageProviders.register(owner, id, provider);
    }

    @Override
    public void registerCleanupParticipant(
            RegistrationOwner owner,
            DeathCleanupParticipantId id,
            @NonNull IDeathCleanupParticipant participant
    ) {
        Objects.requireNonNull(participant, "participant is marked non-null but is null");
        cleanupParticipants.register(owner, id, participant);
    }

    public List<RegisteredComponent<DeathResolverId, IDeathCauseResolver>> resolvers() {
        return resolvers.entries();
    }

    public List<RegisteredComponent<DeathMessageProviderId, IDeathMessageProvider>> messageProviders() {
        return messageProviders.entries();
    }

    public List<RegisteredComponent<DeathCleanupParticipantId, IDeathCleanupParticipant>> cleanupParticipants() {
        return cleanupParticipants.entries();
    }

    public void clearOwner(@NonNull RegistrationOwner owner) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        resolvers.clearOwner(owner);
        messageProviders.clearOwner(owner);
        cleanupParticipants.clearOwner(owner);
    }

    public void clear() {
        resolvers.clear();
        messageProviders.clear();
        cleanupParticipants.clear();
    }

}
