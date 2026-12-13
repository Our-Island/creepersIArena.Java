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

ReplayWindow retains 4,096 decisions, including rejections. An evicted envelope's observed revision
and all earlier revisions expire. A retained duplicate returns DUPLICATE. Older unretained input
returns STALE. A full window of rejections at the current revision returns BUSY for further
rejections until an accepted transition advances the revision. Reuse an ID only with its original
envelope. Persistent transactions still require durable business keys.

IndependentPlayerEffect uses the source participation as its ordering key. Different keys may
overlap. Ordinary effects wait for all preceding keys and block later work until complete. Session,
phase and participation scopes prevent retired work from starting or completing into a replacement.
A listener receives the initial snapshot and a buffer of 32 later snapshots. Overflow discards the
oldest buffered observation. Use commands for lossless work.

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

BattleMatch checks eligibility and counts online fighters before submitting a kill to BattleReducer.
BattleScore compares team identities before normalizing the credited team. Two unassigned players
can generate progress, with the kill stored under team zero and omitted from summaries. The
immutable score preserves the configured progress cap while kills continue to accumulate.

[BattleScoreTest](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/battle/BattleScoreTest.kt)
runs the BattleScoring test fixture through the session manager. Its roster contains online fighters
only. Three fighters yield 75 points for a kill. After departure and re-entry with a new generation,
the old victim token is rejected and two remaining fighters yield 100 points. Replays, self kills,
friendly fire and departed attackers leave the score unchanged.

A separate Paper 26.3-273 run used the production plugin and two local clients in swamp. The
disposable configuration set the rotation target to 100. One attributed kill produced a single team
kill in the client summary and one arena rotation. Production still uses its existing player
lifecycle. The isolated engine never writes to the production roster.
