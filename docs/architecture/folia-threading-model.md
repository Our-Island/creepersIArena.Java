# Paper and Folia scheduling

Both platforms use the
same [scheduler contracts](../../cia-paper-api/src/main/kotlin/top/ourisland/creepersiarena/paper/api/Platform.kt).
Implement them in paper-adapter.
See [Paper scheduling](https://docs.papermc.io/paper/dev/folia-support/)
and [Folia region ownership](https://github.com/PaperMC/Folia).

| Port   | Work                                                                                                       | Invalidation                                                                             |
|--------|------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------|
| global | Global pulses, console work and coordination without world objects                                         | Reject new tasks during shutdown                                                         |
| region | Locate by world UUID and chunk. Resolve blocks and check ownership inside the callback                     | Invalidate on world unload or target change. Never write into a later round              |
| entity | Follow the entity through a registered scheduler handle. Recheck UUID, connection generation and ownership | Return RETIRED, cancel pending tasks and avoid reading retired entities                  |
| async  | Files, pure computation and background work independent of platform state                                  | Complete exceptionally on failure. Cancellation alone cannot establish database rollback |

A zero delay means the next scheduling opportunity. Reject negative delays. Task.close is
idempotent. Return CANCELLED for cancellation before execution, REJECTED for scheduling failure and
COMPLETED for success. Propagate exceptions through CompletionStage.

Capture only IDs and immutable data. Floor negative coordinates when converting to chunks. Split
work by entity or chunk, coordinate through completion messages and validate lifetime in every
callback. Owning an entity does not imply ownership of distant blocks.

For the same two positions, the isolated probe reported ownsOther as true on Paper and false in both
directions on Folia. This demonstrates separate region ownership, without establishing simultaneous
execution. Migrate remaining global entity access before declaring production support.

## Adapter ownership

PaperScheduler records an entity scheduler and weak reference while the entity is accessible. Player
join and quit events establish and invalidate the binding. Bind other entities on their owning
thread before using ID-based effects. Each dispatch checks the original registration. Looking up an
entity by UUID on a worker failed on both servers during integration testing.

PaperEffects awaits each scheduled operation without blocking a region. Cancellation closes pending
tasks. Teleport completion includes the asynchronous transfer. Fan-out returns results in input
order, while execution order across entities and regions is independent. DatabaseWorkers uses the
configured bounded queue and worker count. Queue saturation rejects work instead of executing JDBC
on the event thread.

## Production integration gate

Gradle checks production bytecode for direct scheduler dependencies in core, Default Content,
paper-api, extension-runtime and paper-plugin. This covers scheduler entry points only. Before
enabling Folia in the production descriptor:

1. Replace global reads of live players in skill, regeneration, particle and mutation loops with
   owner-local operations and published data. Compare eligibility, clock ordering, hotbar updates
   and viewer selection against Paper.
2. Extend the [single-owner mode scenarios](mode-parity.md) to production matches spanning regions.
   Replace direct audience, spawn and arena reads with published snapshots and owned effects. Verify
   concurrent claims, projectile ownership, scoring, phase changes and reconnects.
3. Exercise the complete plugin on both servers with loaded and unloaded chunks, multiple regions,
   failed transfers, reload and shutdown. Require equivalent gameplay and zero ownership violations.
