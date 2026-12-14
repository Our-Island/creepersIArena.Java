# Sessions and commands

[GameModeDefinition](../../cia-game-api/src/main/kotlin/top/ourisland/creepersiarena/game/api/Game.kt)
holds immutable configuration and a factory. Each call to createSession creates independent logic
and state. Never reuse counters, participants, random sources, tasks or boss bars across sessions.
GameSession exposes observation, snapshots and submission. Only
[GameSessionRuntime](../../cia-game-runtime/src/main/kotlin/top/ourisland/creepersiarena/game/runtime/GameSessionRuntime.kt)
writes state.

## Command order

1. Convert inputs into immutable envelopes. Include a command ID for deduplication, the session ID
   and the revision used to decide the command. Include the phase for phase-specific work and the
   player, connection and participation generation for player actions.
2. Each session has a 1,024-entry mailbox and one consumer. Queue low-frequency domain commands
   only. Keep raw movement events out. Successful enqueue determines order. The consumer assigns
   sequence numbers starting at one. Return CLOSED after shutdown. Track queue depth, peak depth,
   age of the oldest entry and rejection count.
3. Check closure, session and generations before deduplicating by command ID. Return STALE for
   future revisions or mismatched identities. Recheck preconditions against current state for older
   revisions. Return DUPLICATE without replaying effects. Business rules may return REJECTED.
   Rejections never advance the revision.
4. Reducers read only current state and explicit inputs, including time, random choices and external
   results. Avoid platform calls, database access, system time and mutable globals. A rejected
   transition must leave state intact and may emit only rejection feedback. On acceptance, increment
   the revision and atomically publish a deeply immutable snapshot before returning ACCEPTED. Read
   player and session data from the same revision.
5. Schedule effects in declaration order. EffectId combines session, sequence and list index. Use
   completion commands to trigger dependent work. CompletionStage reports the command decision.
   Effects can finish later. Deduplicate their results separately, record failures and timeouts and
   use durable business keys for idempotent economic writes.

The session owns queued commands even when callers cancel their wait. Observers receive the current
snapshot and then increasing revisions until they close the subscription. Isolate observer failures
from the actor. Kotlin Flow may conflate snapshots. Transactions, commands, individual prompts and
clock steps require lossless delivery.

## Capacity and ordering

The mailbox returns BUSY when admission fails, CLOSED after shutdown. The actor also checks capacity
for the entire effect list before publishing state. At most 1,024 effects may be outstanding. BUSY
permits retry with the same envelope. Effect results suspend on a full mailbox. An impossible
follow-up effect reservation fails the session visibly.

Lifecycle commands wait outside the actor for effect capacity and retry the original envelope. The
actor can still process phase cancellation and effect results. An individual capacity wait returns
BUSY after ten seconds. A lifecycle transition exceeding the entire capacity returns REJECTED
without publishing state. Neither case terminates the actor.

ReplayWindow retains 4,096 decisions, including rejections. An evicted envelope's observed revision
and all earlier revisions expire. A retained duplicate returns DUPLICATE. Older unretained input
returns STALE. A full window of rejections at the current revision returns BUSY for further
rejections until an accepted transition advances the revision. Reuse an ID only with its original
envelope. Persistent transactions still require durable business keys.

IndependentPlayerEffect uses the source participation as its ordering key. Different keys may
overlap. RecipientEffect uses the recipient’s current participation for ordering, cancellation and
completion. Battle sends progress to the killer only when the BATTLE phase allows it. The scoring
test delays both notifications until after the first victim disconnects and rejoins. Both reach the
same killer in order. Ordinary effects wait for all preceding keys and block later work until
complete. Session, phase and participation scopes prevent retired work from starting or completing
into a replacement. A listener receives the initial snapshot and a buffer of 32 later snapshots.
Overflow discards the oldest buffered observation. Use commands for lossless work.

## Host submission and Battle scoring

GameSessionManager.start and active return
[RunningSession](../../cia-game-runtime/src/main/kotlin/top/ourisland/creepersiarena/game/runtime/RunningSession.kt).
Use send for an immediate Kotlin command. For delayed work, call prepare at the decision point with
the participation token from that event. Retain the resulting envelope for retries. When a listener
already has a decision snapshot, build its envelope from that snapshot. Reading a later revision
could bind the action to the wrong phase. Java extensions still submit an envelope through
GameSession and receive a CompletionStage.

GameSessionManagerTest checks cancellation on both paths, command order, phase changes and leaving
the match. OwnershipProbe submits competing claims through GameSession and sends an older envelope
through RunningSession before and after session replacement.

BattleRules checks participation and counts in-game fighters in the death snapshot before submitting
a kill to BattleReducer. BattleScore compares team identities before normalizing the credited team.
Two unassigned players can generate progress, with the kill stored under team zero and omitted from
summaries. The immutable score preserves the configured progress cap while kills continue to
accumulate.

[BattleScoreTest](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/battle/BattleScoreTest.kt)
exercises BattleRules through GameCoordinator and the session manager. A kill earns 75 points with
three active fighters and 100 with two. Reconnecting invalidates the victim's previous participation
token. The victim keeps the selected team after respawn, and a death attributed to the attacker's
previous participation leaves the score unchanged.

A separate Paper 26.3-273 run used the production plugin and two local clients in swamp. The
disposable configuration set the rotation target to 100. One attributed kill produced a single team
kill in the client summary and one arena rotation. That run predates the production switch to
GameCoordinator. The isolated probe has its own roster. Repeat the replay against the packaged
plugin to verify the production player lifecycle.

## Arena-specific rules and Steal sessions

SessionPlayerModes resolves the settings and rules together after arena selection. A native respawn
and its mailbox command read the policy of the roster they observed. PlayerLifecycleTest rotates
between two arenas and checks that a respawn plan for the first is rejected in the second. The
adapter probe on Paper 26.3 build 273 and Folia 26.3 build 30 passed with one PlayerEvents listener
reading the active roster.

[StealPlayerRulesTest](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/steal/runtime/StealPlayerRulesTest.kt)
runs a three-player session through the mailbox. Cancelling readiness interrupts the countdown. A
subsequent click retains the team preference. The tour includes the unready observer, while job
selection and round entry include only the locked roster. A mining frame with an outstanding claim
holds the round open. After the claim closes, the mining win precedes elimination. A delayed frame
from the previous phase cannot score again. The final celebration returns the entire audience to the
hub.

This session test uses the same StealReducer and MiningRound as the server. Production invokes the
reducer through StealPlayerRules and the session mailbox. The in-memory session test does not verify
Bukkit inventory updates, event delivery or switching the production clock to the session manager.

## Host configuration checks

On Paper 26.3 build 273 and Folia 26.3 build 30 a local Java extension resolved the Battle and Steal
settings during enable. The check covered the default swamp spawns, the red, blue and default hall
groups, distinct arena anchors, separate hub and death locations, seven jobs, two pages and a
five-second leave delay. Resolving hall for Battle threw before player state creation. The extension
then failed deliberately. Each server disabled and released it once, restarted with the failure
removed, loaded all three extensions and reloaded twice. This exercises the host service
independently of the production game clock.
