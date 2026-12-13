# Player lifecycle

PlayerLifecycleManager owns connection data. PlayerReducer runs inside the session actor.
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

## Phase 7 implementation

[PlayerRules](../../cia-game-api/src/main/kotlin/top/ourisland/creepersiarena/game/api/player/PlayerRules.kt)
defines platform-independent rules and roster views. The host supplies PlayerModes to extensions
when a player effect dispatcher is installed. GameCoordinator serializes login, departure, reload,
rotation and shutdown. Connection commands wait for mailbox admission. Public commands retain
bounded admission and receipts. The actor publishes mode and roster changes in one revision.

Use the reload settings factory to resolve locations and ability decisions for the selected mode and
arena on rotation. AbilityService.configured evaluates configuration and admin restrictions.
PlayerSettings copies the decisions and job IDs. A denial takes precedence over a mode allowance.
The player rules can evaluate a player or the whole game. Missing abilities are disabled. PlayerView
applies kits, job persistence and entry hooks on the player owner.

One logical second runs mode actions, respawns, pending leaves and combat expiry in order.
Environmental damage keeps a recent non-self attacker and the new cause. Attribution and streaks
remain valid at 600 and 1,200 ticks respectively. A respawn decision of Hub preserves the existing
membership, as in GameFlow. An explicit leave from play detaches the member. A missing spectator
point on join uses the arena anchor plus eight blocks. A missing point on explicit respawn uses the
death lobby.

PlayerLifecycleTest exercises real mailbox transitions, including concurrent deadlines, restored
connections, kit selection, role and team changes, disabled abilities, duplicate completions,
departure and failure cleanup. LifecycleProbe runs separately from production. Two clients on Paper
26.3 build 273 and Folia 26.3 build 30 exercised login, kit reload, transfer to x=8192, death,
client respawn, re-entry, rotation, stale input and disconnect.

### Folia first respawn location

Paper delivered PlayerRespawnEvent and accepted the location synchronously. In the Folia run the
client first appeared at world spawn without that event. A session-owned entity observer detected
the living player and submitted ObservedRespawn. The actor accepted a single transition and the
owner restored the planned location. The client can see the initial world spawn. Keep this
difference open for the integration gate. The production plugin still uses v1 and does not declare
Folia support.
