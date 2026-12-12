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
