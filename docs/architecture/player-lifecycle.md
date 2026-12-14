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
arena on rotation. AbilityService.rules freezes configuration and admin restrictions. An admin
override or ability reload resolves the active mode and arena rules under the coordinator's
lifecycle lock. The session mailbox publishes the new rules and disabled respawn fallback together.
Removing a configured rule restores the default denial. Existing snapshots retain their decisions.
This update leaves lobby inventories and participation unchanged. PlayerSettings copies the rules
and job IDs. A denial takes precedence over a mode allowance. Mode and arena phase lists intersect.
An empty intersection disables the ability in all phases. Steal checks tour and selection
permissions for the destination phase before changing stage. The player rules can evaluate a player
or the whole game. Missing abilities are disabled. PlayerView applies kits, job persistence and
entry hooks on the player owner.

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
difference open for the integration gate. In the full plugin replay, the first Paper teleport after
lethal damage was the configured death lobby. Folia sent the world spawn instead. Production does
not declare Folia support.

### Rotation and leave replay

On Paper 26.3 build 273, a rotation during the death screen produced a rejected hub teleport. The
detached player now waits for a live entity on its owner. A native return to HUB, a replacement
connection or a new participation cancels that work. With a two-second client respawn delay, both
Paper and Folia 26.3 build 30 returned the player to the hub. Folia still sent the world spawn
first. The later death in the same match reached the death lobby and the player re-entered the
arena.

Three Folia client traces showed health 16 followed by 20 without a separate 18 packet. Another run
showed every step from 4 to 20 on both platforms. In the timed replay, the Folia client received the
arena teleport after 16 and before 20. Paper received 18 before the transfer. Both returned to full
health. The global countdown can decrement on the next one-second boundary, while recovery starts on
the player owner and waits 20 ticks per step. The exact packet sequence remains an open parity
check.

The leave replay issued the second command three seconds after the first. Both clients observed 5,
4, 3 followed by 5, 4, 3, 2 and a single hub transfer. Each server logged one COMMAND departure for
that player and one KICK departure for the other player.

### Rotation in the session engine

BattleRotationTest blocks the hub transfer while a replacement is pending. The result message
precedes the transfers. The retiring session rejects another logical step. The next arena starts
only after the transfers and old session cleanup. When a victim is still on the death screen, the
other player's transfer completes independently. The new roster accepts one observed respawn for the
victim and routes it to the hub. The tests use the in-memory session engine. The production replay
still exercises the existing game clock.

The later two-client replay after consolidating Steal readiness and Battle team selection matched
all 48 ordered messages per team on both servers. Both clients received every health update from 4
to 20 in that run. Folia still delivered the initial world spawn.

### Spawn terrain in the replay

With independent world seeds, the Folia client lost health again after reaching 20. The saved chunks
contained stone at Y 99 through 102 at all three Battle spawn columns on Folia and air on Paper.
With the same seed (-1997839050788931389) on both servers, all six columns contained air at those
heights. Both clients received 4, 6, 8, 10, 12, 14, 16, 18 and 20 without further damage before
disconnect. Folia still delivered the initial world spawn. The fixture changed only the seed and
kept the configured coordinates. Both servers saved the selected job under
`creepersiarena:selected_job` for both players.

### Battle recovery after the coordinator cutover

Battle records the victim's participation and session when the resolved event arrives. The MONITOR
respawn listener defers the first recovery step to the entity owner. If the actor still marks that
participant dead in game, recovery waits for the countdown transition before measuring elapsed
ticks. Quit removes the pending work on the same owner. When the platform reports no respawn event,
the observer's accepted countdown transition marks its first death kit separately. Applying this kit
emits ObservedRespawnEvent. Ordinary kit refreshes on reload leave recovery alone. Repeating work
checks the session and participation each tick. Session cleanup awaits restoration of the affected
players' maximum health on their owners.

The earlier server traces predate this wiring. Recheck both paths and interruption by arena rotation
before relying on those traces for the new host.
