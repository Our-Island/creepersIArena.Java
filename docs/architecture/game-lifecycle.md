# Session lifecycle

One GameSessionManager serializes management requests independently of the session actor. Avoid
circular waits between them. GameCoordinator serializes player connections, reloads, starts and
rotations. Track the rotation cursor and last arena separately for each mode.

| State    | Work                                                                     | Exit                                                                |
|----------|--------------------------------------------------------------------------|---------------------------------------------------------------------|
| CREATED  | Validate definition, disable policy, arena and owner                     | Claim the startup slot and enter STARTING                           |
| STARTING | Create logic, state, child scopes and effect owners                      | Publish ACTIVE with a complete snapshot or enter FAILED             |
| ACTIVE   | Accept commands and coordinate players, phases and clocks                | End, replacement or unload enters ENDING. Fatal errors enter FAILED |
| FAILED   | Reject requests and record the cause and last sequence                   | Enter ENDING                                                        |
| ENDING   | Close intake, clear pending work, run terminal effects and await cleanup | Enter ENDED after cleanup                                           |
| ENDED    | Return the same completion on repeated termination                       | Release the slot and retire the ID                                  |

Validate the target mode and arena first. Select the candidate at the cursor modulo list size. If it
matches the last arena and alternatives exist, advance once. Update the cursor and history. Explicit
selections update history only. Preserve the existing failure on empty lists.

Administrative switches use GameCoordinator.start. The manager validates the target before closing
the old session. The coordinator carries lobby selections forward and submits fresh logins. If
replacement fails after the old session ends, it attempts to return connected players to the hub.
Cancellation during shutdown skips those transfers. A rejected target leaves an active session
intact.

Battle rotation requires the expected session identity and restores existing connections. Verify the
broadcast, hub transition and single rotation against the previous replay. On full reload the
coordinator reads current connections under the lifecycle lock. With no active game it sends them to
the hub. With a game it refreshes lobby kits and restores missing members.

For a return to the hub outside a session, schedule each player on its entity owner. The coordinator
awaits all pending teleports before admitting another start. A declined transfer or an exceptional
teleport is logged. A scheduling failure is reported after the remaining players finish.

After the final Steal celebration, ToHub resets mode state and the session can wait for another
round. Close an active session before removing its mode factory. Log recoverable tick failures and
emit no actions. Enter FAILED when the actor dies or state becomes unreliable.
