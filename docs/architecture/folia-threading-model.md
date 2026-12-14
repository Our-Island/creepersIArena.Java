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
paper-api and paper-plugin. This covers scheduler entry points only. Before enabling Folia in the
production descriptor:

1. Replace global reads of live players in skill, regeneration, particle and mutation loops with
   owner-local operations and published data. Compare eligibility, clock ordering, hotbar updates
   and viewer selection against Paper.
2. Extend the [single-owner mode scenarios](mode-parity.md) to production matches spanning regions.
   Replace direct audience, spawn and arena reads with published snapshots and owned effects. Verify
   concurrent claims, projectile ownership, scoring, phase changes and reconnects.
3. Exercise the complete plugin on both servers with loaded and unloaded chunks, multiple regions,
   failed transfers, reload and shutdown. Require equivalent gameplay and zero ownership violations.

## Ownership review for the consolidated runtime

The [listener inventory](event-decision-model.md#production-listener-inventory-for-the-kotlin-paper-boundary)
covers immediate decisions separately from queued transitions. PaperEventBridge applies cancellation
and its callback before submitting the optional command. The actor checks session, phase,
participation and operation again. PlayerPresentation checks the current connection and snapshot
inside the entity callback. A cancelled waiter can leave a native teleport in progress. Verify the
final location, absence of stale kit writes and retirement of the original connection when a player
changes region, disconnects or reconnects during that transfer.

Administrative replies use the caller of a proxy, the entity scheduler for entities, a captured
world UUID and chunk for command blocks, and global scheduling for other senders. Check rejection
and retirement separately. Never reroute a retired player's reply to a newer connection.

| Creation path        | Capture site                                                              | Evidence still needed                                                                                |
|----------------------|---------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------|
| Default mode         | PluginBootstrap starts the coordinator during enable                      | Verify world and lobby access on the startup owner.                                                  |
| Administrative start | The coordinator validates the requested mode and arena before replacement | Exercise a sender outside the destination region and a failed replacement.                           |
| Rotation             | The old session schedules replacement outside its actor                   | Verify the owner after waiting for shutdown. The parent scope alone gives no world ownership.        |
| Reload               | PluginBootstrap prepares player settings on the global scheduler          | Check rollback and the next creation after reload. Global scheduling alone gives no block ownership. |

GameSettings resolves the mode and arena and captures lobby, death and anchor points. ModeSettings
copies spawn groups into immutable lists of points. Battle parses its configuration immediately.
Steal also reads the spectator fallback, target count and tour size. The live arena, lobby UI,
mining and presentation stay with the provider. Keep the factory boundary under ADR-006 review until
owner-safe capture is demonstrated on all four paths.

Cross-owner work remains open for Avenger and Ysahan blink destinations, Moison world-wide entity
selection, Wolong stand movement, nearby searches, projectile shooters, mutation and regeneration
targets, particle viewers, boss bars and mode audiences. A Bukkit lookup cannot authorize access to
the returned player. Compare radius, candidate order, event cancellation and tick before moving any
synchronous selection to another region. Block changes spanning chunks require each chunk's owner.
Keep production Folia support disabled pending the full integration gate.
