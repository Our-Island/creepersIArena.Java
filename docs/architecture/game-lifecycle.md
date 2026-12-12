# Session lifecycle

One GameSessionManager serializes management requests independently of the session actor. Avoid
circular waits between them. GameCoordinator distinguishes ordinary starts from administrative
switches. Track the rotation cursor and last arena separately for each mode.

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

Administrative switches run EndGameAndBackToHub before ending the old session and starting its
replacement. Battle rotates through Broadcast → ToHub → RotateArena exactly once. Stop the old
session, hide its UI and clean up its resources at most once. Never publish partial startup state or
retry automatically after failure.

Keep Broadcast, ToHub, EnterGame, ToSpectate, EndGame, RotateArena and EndGameAndBackToHub distinct.
After the final Steal celebration, ToHub resets mode state and the session can wait for another
round. Close an active session before removing its mode factory. Log recoverable tick failures and
emit no actions. Enter FAILED when the actor dies or state becomes unreliable.
