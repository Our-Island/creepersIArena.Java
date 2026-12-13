package top.ourisland.creepersiarena.core.bootstrap.discovery;

import top.ourisland.creepersiarena.api.game.mode.GameModeId;
import top.ourisland.creepersiarena.api.game.mode.IGameMode;
import top.ourisland.creepersiarena.api.identity.RegistrationOwner;
import top.ourisland.creepersiarena.api.job.IJob;
import top.ourisland.creepersiarena.api.job.JobId;
import top.ourisland.creepersiarena.api.skill.ISkillDefinition;
import top.ourisland.creepersiarena.api.skill.SkillId;
import top.ourisland.creepersiarena.core.bootstrap.IBootstrapModule;
import top.ourisland.creepersiarena.core.identity.DuplicateRegistrationException;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.core.identity.OwnedRegistry;
import top.ourisland.creepersiarena.core.identity.RegisteredComponent;
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistrationValidator;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class ComponentCatalog {

    private final NamespaceRegistry namespaces;
    private final RegistrationOwner coreOwner;
    private final Map<String, RegisteredComponent<String, IBootstrapModule>> modules = new LinkedHashMap<>();
    private final OwnedRegistry<JobId, IJob> jobs;
    private final OwnedRegistry<SkillId, ISkillDefinition> skills;
    private final OwnedRegistry<GameModeId, IGameMode> modes;

    public ComponentCatalog() {
        this(new NamespaceRegistry());
    }

    public ComponentCatalog(
            @NonNull NamespaceRegistry namespaces
    ) {
        Objects.requireNonNull(namespaces, "namespaces is marked non-null but is null");
        this.namespaces = namespaces;
        this.coreOwner = namespaces.coreOwner();
        this.jobs = new OwnedRegistry<>(namespaces);
        this.skills = new OwnedRegistry<>(namespaces);
        this.modes = new OwnedRegistry<>(namespaces);
    }

    public NamespaceRegistry namespaces() {
        return namespaces;
    }

    public synchronized void registerModule(@NonNull IBootstrapModule module) {
        Objects.requireNonNull(module, "module is marked non-null but is null");
        var entry = new RegisteredComponent<>(
                coreOwner,
                module.name(),
                module
        );
        var existing = modules.putIfAbsent(module.name(), entry);
        if (existing != null) {
            throw new DuplicateRegistrationException(
                    module.name(),
                    existing.owner(),
                    existing.value(),
                    coreOwner,
                    module
            );
        }
    }

    void registerCoreJob(@NonNull IJob job) {
        Objects.requireNonNull(job, "job is marked non-null but is null");
        registerJob(coreOwner, job);
    }

    public synchronized void registerJob(
            @NonNull RegistrationOwner owner,
            @NonNull IJob job
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(job, "job is marked non-null but is null");
        jobs.register(owner, job.id(), job);
    }

    void registerCoreSkill(@NonNull ISkillDefinition skill) {
        Objects.requireNonNull(skill, "skill is marked non-null but is null");
        registerSkill(coreOwner, skill);
    }

    public synchronized void registerSkill(
            @NonNull RegistrationOwner owner,
            @NonNull ISkillDefinition skill
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(skill, "skill is marked non-null but is null");
        SkillRegistrationValidator.validate(owner, skill, this::ownerOfJob);
        skills.register(owner, skill.id(), skill);
    }

    public @Nullable RegistrationOwner ownerOfJob(JobId jobId) {
        var registered = jobs.get(jobId);
        return registered == null
                ? null
                : registered.owner();
    }

    void registerCoreMode(@NonNull IGameMode mode) {
        Objects.requireNonNull(mode, "mode is marked non-null but is null");
        registerMode(coreOwner, mode);
    }

    public synchronized void registerMode(
            @NonNull RegistrationOwner owner,
            @NonNull IGameMode mode
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(mode, "mode is marked non-null but is null");
        modes.register(owner, mode.mode(), mode);
    }

    /**
     * Commits a component batch after complete validation.
     */
    public synchronized void registerComponents(
            @NonNull RegistrationOwner owner,
            @NonNull List<IJob> discoveredJobs,
            @NonNull List<ISkillDefinition> discoveredSkills,
            @NonNull List<IGameMode> discoveredModes
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(discoveredJobs, "discoveredJobs is marked non-null but is null");
        Objects.requireNonNull(discoveredSkills, "discoveredSkills is marked non-null but is null");
        Objects.requireNonNull(discoveredModes, "discoveredModes is marked non-null but is null");
        validateComponents(owner, discoveredJobs, discoveredSkills, discoveredModes);
        jobs.registerAll(owner, jobRegistrations(discoveredJobs));
        skills.registerAll(owner, skillRegistrations(discoveredSkills));
        modes.registerAll(owner, modeRegistrations(discoveredModes));
    }

    /**
     * Validates an annotation-discovered component batch without mutating the catalog.
     */
    public synchronized void validateComponents(
            @NonNull RegistrationOwner owner,
            @NonNull List<IJob> discoveredJobs,
            @NonNull List<ISkillDefinition> discoveredSkills,
            @NonNull List<IGameMode> discoveredModes
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        Objects.requireNonNull(discoveredJobs, "discoveredJobs is marked non-null but is null");
        Objects.requireNonNull(discoveredSkills, "discoveredSkills is marked non-null but is null");
        Objects.requireNonNull(discoveredModes, "discoveredModes is marked non-null but is null");
        var jobRegistrations = jobRegistrations(discoveredJobs);
        var skillRegistrations = skillRegistrations(discoveredSkills);
        var modeRegistrations = modeRegistrations(discoveredModes);

        jobs.validateAll(owner, jobRegistrations);
        modes.validateAll(owner, modeRegistrations);

        Map<JobId, RegistrationOwner> proposedJobOwners = new LinkedHashMap<>();
        discoveredJobs.forEach(job -> proposedJobOwners.put(job.id(), owner));
        for (var skill : discoveredSkills) {
            SkillRegistrationValidator.validate(
                    owner,
                    skill,
                    jobId -> proposedJobOwners.containsKey(jobId)
                            ? proposedJobOwners.get(jobId)
                            : ownerOfJob(jobId)
            );
        }
        skills.validateAll(owner, skillRegistrations);
    }

    private List<OwnedRegistry.Registration<JobId, IJob>> jobRegistrations(List<IJob> values) {
        return List.copyOf(values).stream()
                .map(job -> new OwnedRegistry.Registration<>(job.id(), job))
                .toList();
    }

    private List<OwnedRegistry.Registration<SkillId, ISkillDefinition>> skillRegistrations(
            List<ISkillDefinition> values
    ) {
        return List.copyOf(values).stream()
                .map(skill -> new OwnedRegistry.Registration<>(skill.id(), skill))
                .toList();
    }

    private List<OwnedRegistry.Registration<GameModeId, IGameMode>> modeRegistrations(List<IGameMode> values) {
        return List.copyOf(values).stream()
                .map(mode -> new OwnedRegistry.Registration<>(mode.mode(), mode))
                .toList();
    }

    public synchronized @NonNull List<IBootstrapModule> modules() {
        return modules.values().stream()
                .map(RegisteredComponent::value)
                .toList();
    }

    public @NonNull List<IJob> jobs() {
        return List.copyOf(jobs.values());
    }

    public @NonNull List<ISkillDefinition> skills() {
        return List.copyOf(skills.values());
    }

    public @NonNull List<IGameMode> modes() {
        return List.copyOf(modes.values());
    }

    public synchronized @NonNull List<RegisteredComponent<String, IBootstrapModule>> registeredModules() {
        return List.copyOf(modules.values());
    }

    public @NonNull List<RegisteredComponent<JobId, IJob>> registeredJobs() {
        return jobs.entries();
    }

    public @NonNull List<RegisteredComponent<SkillId, ISkillDefinition>> registeredSkills() {
        return skills.entries();
    }

    public @NonNull List<RegisteredComponent<GameModeId, IGameMode>> registeredModes() {
        return modes.entries();
    }

    public void clearOwner(
            @NonNull RegistrationOwner owner
    ) {
        Objects.requireNonNull(owner, "owner is marked non-null but is null");
        jobs.clearOwner(owner);
        skills.clearOwner(owner);
        modes.clearOwner(owner);
    }

    public @Nullable RegistrationOwner ownerOfSkill(SkillId skillId) {
        var registered = skills.get(skillId);
        return registered == null
                ? null
                : registered.owner();
    }

    public @Nullable RegistrationOwner ownerOfMode(GameModeId modeId) {
        var registered = modes.get(modeId);
        return registered == null
                ? null
                : registered.owner();
    }

}
