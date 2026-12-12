# Player lifecycle

PlayerLifecycleManager owns connection data. PlayerStateReducer serializes changes to participation.
Reconnecting replaces the connection ID. Rejoining a session replaces the participation generation.
Track membership separately from player state so a player in HUB can remain attached to a session.

| Input              | Decision and ordered effects                                                                                                                                                                                                                                                           |
|--------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Login              | Create the connection on the next entity tick after MONITOR. Clear respawn and leave requests. With no session or in Battle, return to HUB. Battle accepts commands and entry zones. During Steal waiting, only a join command sets readiness and AttachToHub. Late arrivals spectate. |
| HUB entry          | Round dwell time up to at least one tick. Cancel on exit. On expiry recheck connection, state, mode capabilities and location.                                                                                                                                                         |
| IN_GAME            | Confirm participation, job, team and spawn. Preserve inventory, effect, teleport and mode hook order. Keep job and team selection UI with its owner.                                                                                                                                   |
| Death and respawn  | Cancel pending leave first. Return to HUB without a session or on a Hub decision. Battle countdowns enter RESPAWN. Steal prefers the first living online teammate, then the arena spectator point. Explicit Spectate without a location uses the death lobby anchor from GameFlow.     |
| Countdown disabled | Return directly for HUB. For SPECTATE set the event location eight blocks above the arena anchor and spectate next entity tick. For IMMEDIATE_RESPAWN or zero wait set the spawn synchronously and reenter next entity tick, falling back to HUB if the game ended.                    |
| Leave              | HUB clears pending work and returns AlreadyInHub. RESPAWN and SPECTATE leave immediately. IN_GAME leaves immediately at zero delay or replaces the remaining seconds. Each logical step processes respawn before leave. Leave at one second remaining and cancel on state changes.     |
| Quit or kick       | Clean up once per connection and retain the first reason. Run onLeave, clear membership, mode data, countdowns, UI and tasks, save dirty data and remove the connection.                                                                                                               |
| Reload or shutdown | Reload restores missing online connections. Return to HUB without a session. Otherwise refresh lobby kits only for HUB and RESPAWN. Shutdown clears pending leaves and respawns before owner cleanup.                                                                                  |

Tag teleports, countdown callbacks and data loads with the connection generation. In-game callbacks
also need session and participation IDs. Reject stale callbacks. Decide respawn locations before
returning from the event. Use published immutable positions for teammates in other regions and
retest any differences caused by stale positions.
