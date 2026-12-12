# Synchronous events and serialized commands

## Two-region probe

The isolated test plugin created and removed ore at (0, 200, 0) and (8192, 200, 0) in a disposable
overworld. Never run it in a user world. On Paper 26.3-273 and Folia 26.3-30 it used simulated
players with real region schedulers, event dispatch and world writes. Each run required two
cancellations, two accepted commands, two rejections and zero errors.

1. Read one atomic snapshot on the owning thread. Decide using IDs, phase, identity, team and
   locally owned facts. HIGH skips cancelled damage. Cancel same-team damage and allow opposing
   teams. At HIGHEST cancel the break, disable drops and clear experience before returning. Never
   wait for the actor or defer cancellation to Flow.
2. Both regions submit at revision zero before consumption starts. Neither submission waits for the
   other region. The consumer sequences by enqueue order. Revalidate the second coordinate against
   current state, then dispatch each removal to its owning region and report completion.
3. After both completions, submit a duplicate coordinate from the old revision. Replace the session
   and submit an old-session command. Neither rejection may change the new game. Order commands
   within a session independently of regional clocks. Check EffectId and generations before
   dispatch, before execution and on completion.

## Production requirements

Disposition.UNCHANGED preserves existing event values, including cancellation by other plugins. The
event bridge synchronously applies event-specific fields. Decision carries only the verdict and
optional follow-up command. The published snapshot determines PvP outcomes. Publish a complete
revision before exposing a join or team change. Resolve projectiles by registered shooter ID without
cross-region reads.

Preserve LOWEST for Steal main-hand interaction and HIGHEST for breaking. The probe deferred setting
AIR to exercise scheduling. Production must retain the original synchronous world change on the
owning region. If exclusivity is needed, atomically validate and reserve the session, round, player
cooldown and coordinate. Submit at most one valid command. The actor must recognize committed
operations and score exactly once. Unauthorized commands cannot generate writes.

Later rejection cannot undo damage or changes already observed by other plugins. Differences in
blocks, feedback, scores or cancellation block listener migration. Phase 5 must exercise real
players, competing claims, phase changes, disconnects, projectiles and downstream listeners.

## Running the isolated adapter probe

Build with `./gradlew :cia-paper-adapter:probeJar`. Install only the classifier JAR ending in
`-probe.jar` in a new disposable server. Use `-Dcia.disposableWorld=true` before `-jar`. The probe
changes blocks, spawns entities and may replace inventory contents. Never run it in a persistent
server. The production plugin does not include this source set or its descriptor.

The [probe](../../cia-paper-adapter/src/probe/kotlin/OwnershipProbe.kt) uses the session actor and
PaperEventBridge. It dispatches synthetic PvP and break events on two owning regions. A MONITOR
listener checks that the block is already AIR. The probe checks projectile attribution, two
competing commands for one coordinate, rejection after replacement and entity retirement.

With `-Dcia.probePlayers=true`, connect two test clients on startup. Wait for `PLAYERS READY`
after both clients have teleported, received messages and passed inventory and position checks.
Disconnect both and require `OWNERSHIP PASS` after retirement of their pending tasks. Check both
ownership log lines and inspect the server log for errors. The isolated test does not run the
production Battle or Steal listeners.

### Verification on 26.3

| Server          | Other location owned at x=0 and x=8192 | Probe with two protocol clients |
|-----------------|----------------------------------------|---------------------------------|
| Paper build 273 | true, true                             | Passed                          |
| Folia build 30  | false, false                           | Passed                          |

Both clients joined through the server protocol. The probe sent each to a separate destination,
checked three apples in slot zero, sent a message and waited for disconnect. Both outstanding entity
tasks retired. PvP and break events were synthetic. The host registered ordinary listeners with
their original priorities and cancellation flags. The check for concurrent claims covers the session
reducer, not the production Steal scoring path.
