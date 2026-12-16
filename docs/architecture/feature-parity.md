# Feature behavior on Paper 26.3

## Runtime boundaries

The plugin owns one ExtensionRuntime. Its registry publishes player mode definitions, and
GameCoordinator serializes login, disconnection, arena replacement and reload. GameSettings supplies
the settings factory. SessionRoster captures the roster used to validate a player request.
Extensions resolve ActiveRoster for read-only decisions and ReadyRequests for readiness changes. The
Paper adapter delivers player events and applies presentation effects.

The [single cutover](../decisions/ADR-007.md) removed the old production host and annotation path
for modes. The production sources compile. Earlier replay results below describe the pre-cutover
host unless explicitly identified as isolated coordinator runs.

## Administrative commands

Mode and skip replies run on the sender's entity owner, the command block's region or the global
scheduler for console commands. A proxy uses its caller's owner. If the requested arena fails
validation, send the warning and the result of automatic selection in order.

The entrance command stores the administrator's selection. At the Phase 10 baseline (f273ba3) no
gameplay listener read this flag. The current entry zone continues to follow the mode configuration.
Changing the command's effect requires a gameplay decision.

## Reload failures

ConfigManager parses the global, arena and skill files before replacing its snapshot. Malformed YAML
aborts the read. A node edit must parse the existing document before saving. The ability service
makes the candidate visible to the synchronous reload callbacks while other threads continue reading
the published configuration. If a callback fails, it reapplies the previous provider settings in
reverse order, including the provider that failed. Rollback failures are attached to the original
exception.

A full reload captures the published configuration, language bundle, arena and lobby maps, job and
skill registrations and ability configuration before invoking module callbacks. The job registry
validates the full replacement before changing its entries. Lobby readers see a complete map.
Validate active session settings before the mutation reset. A synchronous failure restores the saved
values without reading the files again. Ability reload during this sequence defers the roster update
to the coordinator's full settings refresh.

The coordinator holds its lifecycle lock through preparation, mailbox acceptance and any rollback,
so a replacement cannot start between failure and restoration. Paper schedules module changes and
rollback on the global owner. The command reports success after the coordinator accepts the settings
and the host schedules restoration for online players. A concurrent full reload fails immediately.
Disable cancels a pending reload before waiting for session cleanup.

Verify failures after each replacement separately. Once the roster accepts the settings, a later
player restoration failure does not revert them. Reapplying provider settings cannot undo arbitrary
external side effects.

## Repeatable checks

Run `./gradlew build :cia-paper-adapter:probeJar --rerun-tasks --no-build-cache` on JDK 25. The
plugin checks include packaging and module dependencies. The following tests pin behavior.

| Area            | Tests                                                                                                                    | Expected behavior                                                                                                                                                         |
|-----------------|--------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Death           | DamageAttributionStoreTest, CombatHistoryTest, DeathCleanupServiceTest                                                   | Environmental credit, expiry, streak labels and independent cleanup gates. A failing participant cannot skip the next one.                                                |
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

| Listener             | Priority | Receive cancelled           | Skip cancelled                                                          |
|----------------------|----------|-----------------------------|-------------------------------------------------------------------------|
| PlayerEvents         | NORMAL   | Quit, death, respawn        | Damage                                                                  |
| MutationListener     | MONITOR  | Resolved death, quit, kick  |                                                                         |
| RegenerationListener | MONITOR  | Interact, quit, kick, death | Damage received and dealt, move, toggle sneak, shoot, consume, teleport |
| SkillUiListener      | HIGHEST  | Interact                    |                                                                         |
| SkillUiListener      | NORMAL   |                             | Click, drag, swap                                                       |
| StoreClickListener   | NORMAL   | Click, close                |                                                                         |
| PlayerDataListener   | NORMAL   | Join, quit                  |                                                                         |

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
SQLite tests use the existing migrations and reopen the same database.
The [database report](database-target-schema.md)
records earlier four-engine and historical data checks. Repeat them with the candidate.

The two-client [mode replay](mode-parity.md) on Paper 26.3 build 273 compares 48 Steal message
fragments per team, countdown, horns, celebrations, Battle progress, rotation and shutdown. After
shutdown, the replay database contained one FIRST_BLOOD entry for
`cia:skill/avenger/normal_hit`, one victim death and one killer credit with a score of one. The
isolated probe passed the mode, respawn, lifecycle and ownership checks on Paper build 273 and Folia
build 30. The probe does not run the production plugin. Full Folia integration and initial respawn
location parity remain open.

## Phase 11 candidate

All rows below await runs of the assembled plugin on **both** Paper and Folia 26.3. The earlier mode
replay and isolated probe establish comparison points. They use different entry points or rosters
and cannot establish parity for this package.

Use the production jar on Paper and the isolated metadata from
`:cia-paper-plugin:foliaCandidate` on Folia. Keep production Folia support disabled until every row
passes. Record the artifact hashes, server builds, configuration, client traces, server logs and
database snapshots for each run. On Folia place players in separate regions and use widely separated
arena positions. Include ownership evidence at both ends of each transfer.

| Scenario                      | Required observation                                                                                                                                        |
|-------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Startup and shutdown          | Ready follows registration and clock startup. Disable stops intake and producers before session cleanup, extension teardown and data flush.                 |
| Embedded Default Content      | Extract one archive and register both modes once without a second installed copy.                                                                           |
| Java extension                | Load the Java example, use its skill and advance its counter mode.                                                                                          |
| Kotlin extension              | Repeat in a separate installation. Both examples claim the same namespace.                                                                                  |
| Join, quit and kick           | Reconnect immediately. Late callbacks for the old connection leave the new roster and kit intact.                                                           |
| Lobby selection               | Compare job, team, page and inventory before and after leaving and rejoining.                                                                               |
| Start, end and rotation       | Compare the Steal countdown, horns and three victories. Battle credits only the killer and rotates once. Check rejected and failed replacements separately. |
| Death and respawn             | Capture the first client location as well as the final kit and position. Investigate the earlier Folia world-spawn observation.                             |
| Skills                        | Compare accepted and cancelled triggers, repeated use inside cooldown and the first eligible tick.                                                          |
| Mutations                     | Observe start, each scheduled change and reset on end and disable.                                                                                          |
| Regeneration                  | Compare eligibility, tick interval, amount and stop conditions with the same configuration.                                                                 |
| Combat                        | Compare attribution, friendly fire, cancellation and single death credit.                                                                                   |
| Entity effects                | Move a target across regions and retire another before delivery. Check owner execution and cleanup.                                                         |
| Block and chunk objectives    | Compare mining progress and cancellation across chunk boundaries and restoration on end.                                                                    |
| Reload                        | Repeat valid and invalid reloads with and without a session. Check kit changes, rollback and single clock delivery.                                         |
| Extension unload and rollback | Fail registration and enable separately. Check owned work, listeners, registry entries and classloader release after each failure and unload.               |
| Persistence                   | Queue writes before shutdown, reopen and compare wallet, cosmetic and player records with accepted operations.                                              |

Release also requires a clean build including boundary and archive checks, both extension suites,
configuration compatibility and the four-engine database compatibility and applicable migration
suites. Record failures and deviations before approving parity.
