# Paper host lifecycle

Each enable creates one host, one scheduler and one extension runtime. HostLifecycle serializes
publication, reload admission and the transition to stopping. Only a ready host accepts commands. A
replacement host has its own bindings and terminal result.

## Startup and ownership

1. Bind the scheduler to existing connections. Register the Paper command lifecycle callback during
   enable. CommandAccess defers handler lookup until the host publishes readiness.
2. Read the host configuration, open storage, run preflight and apply the two core migrations.
   Extract the bundled extension and let ExtensionRuntime order providers.
3. Each provider sees its own PaperContent plus PaperTasks, IDatabaseService and
   IDatabaseMigrationRegistry. Validate all installation requests and job and skill contributions
   before installing files. Reload configuration, reject a changed database selection and build
   Features once. Run additional migrations before returning the feature services to providers.
   Features.publish lists the 22 additional service tokens explicitly. Each registration owns its
   cleanup.
4. Activate providers, then start the configured player mode. No default is valid. An unavailable
   configured mode or failed session creation prevents publication. Immediate completion stays in
   the enable window. Suspended startup hands publication back to the global scheduler. The original
   host must still be starting. Rejected handoff initiates cleanup.
5. Register provider listeners, then player connections, player events, lobby entry, player state,
   player data, store clicks, lobby UI, skill UI, mutation and regeneration. Start periodic flush,
   cosmetics, skills, mutation, regeneration and game ticks in that order. Restore online players
   before marking the host ready.

## Reload

GameCoordinator holds its lifecycle lock through preparation, acceptance and rollback. Capture
configuration, translations, arenas, lobbies, ability settings, jobs and skills before loading the
candidate. Defer mutation reset during provider reload until active settings resolve. Keep admin
toggles, the current session, listeners and clocks. Translations holds a separate bundle per host.
Ability callbacks receive detached candidate sections. AbilitySettings owns the parsed document and
supplies the same snapshot to validation and rule calculation. Only the thread holding the reload
lock sees the candidate during synchronous provider lookups. Concurrent readers retain the previous
snapshot until all providers accept the candidate. Restore checkpoints in reverse order on failure
before acceptance. Attach cleanup failures to the original exception.

Restoring memory cannot undo user file edits, committed migrations, external provider side effects
or effects already reset. After acceptance, delivery failure does not revert the settings. Without a
session the coordinator restores hub presentation from the connection snapshot.

## Shutdown

Stop admission, cancel reload and pending startup, unregister listeners and cancel producers in
reverse order. Stop sessions, reset mutations while their providers are loaded, unload providers in
reverse dependency order and release feature state. The session timeout is ten seconds within a
25-second startup and runtime drain. Coroutine cancellation is cooperative.

Queue the participant flush behind accepted writes in the reserved writer slot. Workers share a
30-second termination budget. Report active and queued work on timeout. Release the data source and
scheduler and cancel the host scope. Disable waits up to 60 seconds for the shared terminal result.
A timeout is a failed shutdown. Repeated disable observes the same completion.

## Verification scope

The assembled archive contained six distinct Kotlin module entries, one byte-identical nested
Default Content archive and no duplicate entries. The four host resources matched the previous core
resources byte for byte. The core migration SQL and checksum literals matched the previous sources.
The nine player-state and four lobby UI handlers retained priority and cancellation settings. All 27
command permission constants retained their values. These are static comparisons.

Before release, exercise failure at each acquisition, delayed startup, missing defaults, repeated
reload, rollback, sender ownership and shutdown during pending work on Paper 26.3. Compare fresh and
existing installations and repeat the [storage checks](database-target-schema.md) on SQLite, H2,
MySQL and PostgreSQL. The [Folia integration gate](folia-threading-model.md) remains separate.
