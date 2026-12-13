# Feature behavior on Paper 26.3

## Runtime boundaries

GameModule constructs one GameManager and one GameFlow. Only that composition root imports the two
implementations. The registration table publishes interfaces for their callers.

| Interface      | Callers                                            | Responsibility                                                                |
|----------------|----------------------------------------------------|-------------------------------------------------------------------------------|
| ActiveGameView | Death, mutation, regeneration, Default Content     | Current game, mode events and runtime                                         |
| ModeView       | Ability context and policy evaluation              | Rules, timeline and player flow in that order                                 |
| ModeRegistry   | Bootstrap, extension registration, diagnostics     | Owner validation, publication, inspection and removal                         |
| GameControl    | Game flow, admin commands, suggestions and startup | Mode lookup, startup, ticks, rotation and stop                                |
| GameLifecycle  | Clock, admin commands and reload                   | Advance one second, return to hub and reconcile players                       |
| PlayerActions  | Commands, connection, lobby and respawn listeners  | Join and leave results, selection, inventory and synchronous respawn location |

The Phase 10 isolation check compiled all projects' main classes with GameManager.java,
GameFlow.java and the composition root GameModule.java excluded, with all tasks rerun and the build
cache disabled. Those three classes were absent from the output. The regular build includes all
three. Production still loads the v1 SPI. Replacing the assembly and removing the implementations
belong to the
[single cutover](../decisions/ADR-007.md).

## Repeatable checks

Run `./gradlew build :cia-paper-adapter:probeJar --rerun-tasks --no-build-cache` on JDK 25. The
plugin checks include packaging and module dependencies. The following tests pin behavior.

| Area            | Tests                                                                                                                    | Expected behavior                                                                                                                                                         |
|-----------------|--------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Death           | DamageAttributionStoreTest, DeathStreakServiceTest, DeathCleanupServiceTest                                              | Environmental credit, expiry, streak labels and independent cleanup gates. A failing participant cannot skip the next one.                                                |
| Mutation        | MutationTimerTest, MutationServiceTest                                                                                   | Weighted draws in registration order, retained fractions, reset on cancellation, failure, expiry or game loss.                                                            |
| Rest            | RestTest                                                                                                                 | Visit every stage in a scaled batch. A replacement player session or match starts at zero.                                                                                |
| Abilities       | AbilityServiceTest                                                                                                       | Configuration and admin restrictions precede policy grants. Failed policies deny and halt evaluation.                                                                     |
| Jobs and skills | BuiltinJobTest, SkillRuntimeTest                                                                                         | Seven sets of base equipment and skill slots, trigger order, activation rejection, scaled cooldown and final-second display.                                              |
| Store           | StoreServiceTest                                                                                                         | Focusing a visible item preserves the order of the rest and never exposes a hidden item.                                                                                  |
| Persistence     | PlayerPersistenceTest, DatabaseWorkersTest                                                                               | Wallet caps and requested deltas, selections and unlocks, purchase history, preferences, language, death totals, rollback, disconnect races, saturation and cancellation. |
| Configuration   | ConfigSnapshotTest                                                                                                       | Changing the original YAML or a returned section leaves published mode, arena and skill settings intact.                                                                  |
| Commands        | CommandTreeRegistrationTest, CommandPermissionTest, CiaKeyArgumentTest, CommandSuggestionsTest, CommandMessageRenderTest | Root commands, permissions, namespaced input, suggestions and rendered feedback.                                                                                          |

## Event comparison

Compared the 26 migrated handlers with 0cbb1d7 by method, event type, priority and
`ignoreCancelled`. The table lists handlers that skip cancelled events separately.

| Listener                       | Priority | Receive cancelled           | Skip cancelled                                                          |
|--------------------------------|----------|-----------------------------|-------------------------------------------------------------------------|
| ArenaDamageAttributionListener | NORMAL   | Quit                        | Damage                                                                  |
| ArenaDeathListener             | NORMAL   | Death, respawn              |                                                                         |
| MutationListener               | MONITOR  | Resolved death, quit, kick  |                                                                         |
| RegenerationListener           | MONITOR  | Interact, quit, kick, death | Damage received and dealt, move, toggle sneak, shoot, consume, teleport |
| SkillUiListener                | HIGHEST  | Interact                    |                                                                         |
| SkillUiListener                | NORMAL   |                             | Click, drag, swap                                                       |
| StoreClickListener             | NORMAL   | Click, close                |                                                                         |
| PlayerDataListener             | NORMAL   | Join, quit                  |                                                                         |

Death resolution clears drops, experience and the vanilla message for in-game victims. The resolving
event precedes cleanup, statistics and broadcast. The resolved event follows them. The callback sets
the respawn location synchronously. Only PaperScheduler calls platform schedulers.
See [clock ownership](game-clock.md) for batch boundaries.

## Persistence and remaining checks

One bounded writer orders player loads, unloads, transactions and flushes. With more than one
configured thread, the remaining workers serve reads. Read completion gives no ordering guarantee
against an outstanding write. A disconnected load cannot publish readiness to a replacement
connection. Death records capture IDs, coordinates and time before entering the JDBC queue.

The synchronous wallet and cosmetic APIs can observe immediate queue rejection. An accepted write
can still fail later. Such failures are logged and do not retroactively revoke a result. H2 and
SQLite tests use the existing migrations and reopen the same database. MySQL, PostgreSQL and
historical data verification remain part of the [database workstream](database-target-schema.md).

The two-client [mode replay](mode-parity.md) on Paper 26.3 build 273 compares 48 Steal message
fragments per team, countdown, horns, celebrations, Battle progress, rotation and shutdown. After
shutdown, the replay database contained one FIRST_BLOOD entry for
`cia:skill/avenger/normal_hit`, one victim death and one killer credit with a score of one. The
isolated probe passed the mode, respawn, lifecycle and ownership checks on Paper build 273 and Folia
build 30. The probe does not run the production plugin. Full Folia integration and initial respawn
location parity remain open.
