# Game clocks

GameTicks count logical ticks. Each GameSeconds unit advances 20 logical ticks. Only the platform
supplies physical ticks. The clock is monotonic. Zero waits and expired deadlines complete
immediately. Repeating timers require a positive period and first fire after one period.
Cancellation, subscription closure, phase changes and session termination release affected waiters.
Check conversion overflow. Tests advance time manually.

| Owner                                | Initial delay and period in server ticks | Scaling and reset                                                                                                                                                                               |
|--------------------------------------|------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| GameTickModule                       | 20, 20                                   | Use gameSecondScale and maxLogicalStepsPerRun. Advance mode actions, respawn, pending leave and combat expiry in order. Advance attribution by 20 ticks. Retain the remainder across rotations. |
| SkillTickTask                        | 1, 1                                     | Use separate skillTickScale and limit. Recreate the accumulator only with the task.                                                                                                             |
| RegenerationModule                   | 1, 1                                     | Multiply serverTickScale by max(0, adminFactor). Above one, the cap must reach at least the ceiling of the factor. Preserve the fallback to one for zero scale.                                 |
| MutationService                      | 1, 1                                     | Use active logicalScale and the configured cap. Clear activeClock on cleanup and the corresponding effect reset.                                                                                |
| CosmeticModule and particle previews | 1, 1                                     | Each uses physical ticks. Cancel when its service or preview stops.                                                                                                                             |
| PlayerDataModule                     | 1200, 1200                               | Flush dirty data asynchronously regardless of game speed.                                                                                                                                       |
| Real time                            | No fixed period                          | Use monotonic time for timeouts and epoch milliseconds for persistence. Preserve wall-clock checks in EntityStateUtils and ysahan Skill2.                                                       |

Each accumulator keeps a separate Double remainder. Replace nonfinite or nonpositive scales with
1.0. Add the scale and run min(max(1, cap), floor(remainder).toInt()) steps. Subtract only completed
steps and clamp negative remainders to zero. Preserve intermediate states and whole steps above the
cap. Record pulse latency, steps, backlog and subscriptions.

## Runtime and verification

[ServerTickSource](../../cia-sdk/src/main/kotlin/top/ourisland/creepersiarena/game/api/Game.kt)
supplies physical repetitions. The adapter returns a cancellable task. GameTickModule owns one
LogicalClock across arena changes. Each logical second publishes 20 ticks and advances the damage
attribution store. The pulse assigns those steps to the session observed at its start. One worker
per session sends them in order. While it runs, later pulses add to a counter. A subsequent pulse
drains at most the configured step cap, including retries. A busy receipt retains the step and its
original observation. Session replacement discards the old session's outstanding steps without
resetting the shared clock's fractional remainder. The monotonic timestamp only counts pulses more
than one server tick late. It never advances gameplay.

SkillTickTask owns a separate accumulator and renders the hotbar once after a batch. Regeneration
runs one service tick per step. MutationService passes the entire batch to the active effect and
resets only on the existing effect reset paths. No domain borrows another domain's remainder.

For Kotlin, use waitFor, waitUntil and pulses from the SDK Kotlin support artifact inside the owning
coroutine. Periodic collection uses absolute deadlines. A slow collector receives intermediate ticks
in order without an unbounded queue. Java subscriptions returned by every must be closed by their
owner. Callbacks run during the pulse and must stay short.

Run the game-runtime tests, including ClockAdaptersTest, for invalid scales, cap changes, retained
backlog, overflow, cancellation, observer cleanup and delayed collection. The session tests cancel
real clock waits on phase changes, participant departure and mode unload.
