# Game clocks

GameTicks count logical ticks. Each GameSeconds unit advances 20 logical ticks. Only the platform
supplies physical ticks. The clock is monotonic. Zero waits and expired deadlines complete
immediately. Repeating timers require a positive period and first fire after one period.
Cancellation, subscription closure, phase changes and session termination release affected waiters.
Check conversion overflow. Tests advance time manually.

| Owner                                | Initial delay and period in server ticks | Scaling and reset                                                                                                                                                                                      |
|--------------------------------------|------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| GameTickModule                       | 20, 20                                   | Use gameSecondScale and maxLogicalStepsPerRun. Run timeline, actions, respawn, pending leave, attribution and kill streaks in order. Advance attribution by 20. Retain the remainder across rotations. |
| SkillTickTask                        | 1, 1                                     | Use separate skillTickScale and limit. Recreate the accumulator only with the task.                                                                                                                    |
| RegenerationModule                   | 1, 1                                     | Multiply serverTickScale by max(0, adminFactor). Above one, the cap must reach at least the ceiling of the factor. Preserve the fallback to one for zero scale.                                        |
| MutationService                      | 1, 1                                     | Use active logicalScale and the configured cap. Clear activeClock on cleanup and the corresponding effect reset.                                                                                       |
| CosmeticModule and particle previews | 1, 1                                     | Each uses physical ticks. Cancel when its service or preview stops.                                                                                                                                    |
| PlayerDataModule                     | 1200, 1200                               | Flush dirty data asynchronously regardless of game speed.                                                                                                                                              |
| Real time                            | No fixed period                          | Use monotonic time for timeouts and epoch milliseconds for persistence. Preserve wall-clock checks in EntityStateUtils and ysahan Skill2.                                                              |

Each accumulator keeps a separate Double remainder. Replace nonfinite or nonpositive scales with
1.0. Add the scale and run min(max(1, cap), floor(remainder).toInt()) steps. Subtract only completed
steps and clamp negative remainders to zero. Preserve intermediate states and whole steps above the
cap. Record pulse latency, steps, backlog and subscriptions.
