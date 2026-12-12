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
2. Each session has one Channel.UNLIMITED and one consumer. Queue low-frequency domain commands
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
5. Copy effects in order. EffectId combines session, sequence and list index. Use completion
   commands to trigger dependent work. CompletionStage reports the command decision. Effects can
   finish later. Deduplicate their results separately, record failures and timeouts and use durable
   business keys for idempotent economic writes.

The session owns queued commands even when callers cancel their wait. Observers receive the current
snapshot and then increasing revisions until they close the subscription. Isolate observer failures
from the actor. Kotlin Flow may conflate snapshots. Transactions, commands, individual prompts and
clock steps require lossless delivery.
