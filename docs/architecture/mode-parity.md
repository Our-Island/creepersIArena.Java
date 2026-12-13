# Battle and Steal parity on 26.3

## Baseline

The reference is commit b025030. ModeDefaultsTest pins the fallback records. The shipped
configuration uses the same values. Battle omits single-game-time and falls back to 600. The
two-client Paper run uses a disposable copy with Steal countdown, tour, selection and both
celebrations set to three seconds, two five-second rounds, score to win two, and a Battle target
of 100. No resource defaults change. Compare messages by team, since tied teams use a random choice.
Compare arena transitions by order, since equally crowded spawns use a random choice.

| Listener                                  | Priority | Skip cancelled | Synchronous behavior                                                                            |
|-------------------------------------------|----------|----------------|-------------------------------------------------------------------------------------------------|
| Battle PvP                                | HIGH     | yes            | Cancel mixed eligibility or a matching non-null team.                                           |
| Battle break and place                    | HIGHEST  | yes            | Cancel for online attached fighters in play.                                                    |
| Battle resolved death and respawn effects | MONITOR  | no             | Record credit, gate feedback, arm recovery and visuals.                                         |
| Steal interact, click, swap and drag      | LOWEST   | no             | Check main hand and non-physical interaction, ready item before ore, slot zero drag in HUB.     |
| Steal damage, PvP and place               | HIGH     | yes            | Protect players outside play, reject missing or matching teams, protect blocks outside waiting. |
| Steal break                               | HIGHEST  | yes            | Cancel in-game breaks, suppress drops and experience only at a valid ore target.                |
| Steal resolved death                      | MONITOR  | no             | Revoke living participation and mining eligibility during play.                                 |

A left click on an ore does not require the pickaxe or the break handler's IN_GAME check. A
successful claim applies optional feedback, interrupts rest, writes AIR without physics and plays
the block sound. A defending or cooling player cannot remove the block. The waiting job selector
stays hidden even when allow-lobby-job-selection is true. The respawn flag only applies outside
waiting and selection. Final victory at the round limit goes to the last round winner. A
simultaneous elimination favors red unless the mining target was already met.

### Recorded client sequence

On Paper build 273 both clients joined hall. The waiting bar counted down 3, 2, 1. Team assignment
preceded the tour title and spectator message. The center and both lane messages preceded team
objectives. Selection displayed the three-second preparation message, job prompt and selection bar.
Each five-second round displayed the horn, role, five objective updates and a time warning after the
third update. Timeout awarded red, followed by score and three celebration updates. Round two
skipped the tour. Red won 2–0, the victory title preceded three final bar updates, then both players
detached. Switching to Battle in swamp and resolving one opposing kill produced progress feedback,
the team summary and one rotation back to swamp.

At each waiting tick refresh the inventory before the bar. Level-up announces countdown start, hat
sounds precede decrement and didgeridoo announces cancellation. Tour entry clears inventory before
spectator mode, title and bell. Each point teleports before chat and enchanting sound. Selection
clears effects and gives resistance and healing before the eye sound. Round resolution gives
resistance before reason and score. Dragon growl starts the intermission and dragon death
accompanies the final title. Celebration launches at most three fireworks per step. Cleanup clears
player data and inventory, applies weakness and healing, hides bars, then returns to HUB.

### Paper replay after migration

On build 273 the two clients produced the same ordered Steal message fragments as the baseline when
grouped by team. Both rounds timed out and red won 2–0. Both clients left the match before the mode
switch. Battle credited the attacker, sent progress to that client and showed both clients the team
summary and completion message. The server rotated once and shut down without errors. The randomized
kill text differed.

This replay covers one Paper scenario. It does not establish Folia support or exercise every ability
configuration. Reducer tests also cover countdown cancellation, skipped phases, simultaneous
elimination, pending ore writes and victory at the round limit.

## Battle review

The Paper baseline and replay each had one kill, one progress update for the killer only, one result
for both clients and one rotation. Kill wording varied. Compare these events by order. Total packet
counts include joining, random effects and disconnect timing and vary between runs. No byte-for-byte
network equivalence is claimed.

| Rule                     | Evidence                                                                                                                                                                                                                                                  |
|--------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Identity and scoring     | BattleScoreTest covers population boundaries, stale participation, unassigned teams, cap and continued kill totals.                                                                                                                                       |
| Team and spawn selection | BattleReducerTest checks returning fighters, forced balancing, tied counts, world separation and the ten-block radius.                                                                                                                                    |
| Rotation                 | BattleReducerTest checks the bar update, hide, result, Hub and rotation order and suppresses duplicate rotation. ModeScenario toggles the two gates and checks live viewers and game actions.                                                             |
| Recovery                 | ModeScenario records a resolved death, invokes the respawn entry point and uses entity scheduler ticks. It checks a disabled pair of gates, a cancelled start, health limits of four and six, resistance, restoration to twenty and cancellation at stop. |

Battle credits a valid kill before querying the feedback ability. ModeScenario makes the feedback
check throw once, observes the original error and requires the next tick to report the target
reached. Disabling feedback for another kill must leave the one-time announcement suppressed. The
production replay separately checks successful delivery to the killer only.

A pending recovery now belongs to the match and the exact player session. Departure closes the task.
A later connection with the same UUID cannot consume a previous recovery. This changes the lifetime
of stale callbacks. Durations, recovery steps and sound settings keep their existing defaults. The
initial Paper plugin trace did not exercise a reconnect during recovery. Review this lifetime change
alongside the event lookup in
[ADR-011](../decisions/ADR-011.md).

## Steal review

The production replay showed seven waiting-bar updates before the countdown, compared with eight in
the baseline. The clients joined on different server ticks. Both runs displayed 3, 2, 1, sounded two
round horns per client and showed three final celebration updates. Excluding readiness text, each
team received the same 48 ordered Steal message fragments, including repeated round and celebration
bar updates. The isolated scenarios below use explicit mode settings and a controlled game host.

| Scenario               | Evidence                                                                                                                                                                                                                                                           |
|------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Defaults and readiness | ModeDefaultsTest and StealReducerTest exercise populations zero through eleven, every feasible ready count, threshold changes and the full default countdown.                                                                                                      |
| Team lock              | StealReducerTest checks excess selections and reproducible random ties. The server scenario checks both selected teams after locking.                                                                                                                              |
| Tour and selection     | StealArenaConfigTest reads custom points. StealReducerTest checks missing points, visit order, selection duration, skipped phases and disabled bars. The server scenario checks the anchor fallback, spectator mode, barriers, the two job flags and pickaxe slot. |
| Objective              | MiningRoundTest covers contention, retired miners and failed writes. StealReducerTest covers deferral and cooldown boundaries. Server events check material and coordinate rejection, defending, cooldown, feedback, rest interruption and both input paths.       |
| Outcomes               | StealReducerTest checks all departure and elimination reasons, mining precedence, the time warnings at 150 and 75 seconds, and a tied total-round finish. Server scenarios exercise a two-win finish and a three-round limit.                                      |
| Cleanup                | The server scenario dispatches death and leave in each phase, checks ability decisions, verifies final firework counts, checks inventory and session cleanup and requires no remaining boss bars.                                                                  |

When selection begins, the mining score resets to zero and the previous round closes. The server
scenario checks that selection has no miners and the next round rejects the previous miner token,
including when the game skips selection.

## Event and ability checks

[ModeScenarioInputs](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/steal/runtime/ModeScenarioInputs.kt)
dispatches inventory and placement events against the clients' actual inventory views and world
blocks. Damage comes from the server damage API. A MONITOR listener records the cancellation
decision independently of health changes and resistance.

- Battle rejects attacks between teammates and attacks with only one fighter. Opposing fighters pass
  the PvP check. Fighters cannot place or break blocks.
- Steal accepts a click and an off-hand swap containing the ready item. Physical interactions and
  off-hand interactions do not toggle readiness. HUB drag protection applies to raw slot zero, which
  differs from the first hotbar slot in the player's open view.
- Steal rejects attacks during selection and allows opposing attacks during play. The test checks
  placement in all seven phases. A pre-cancelled break leaves drops and rest unchanged.
- The host checks ability reasons and phases, including barrier synchronization. A mixed
  configuration skips the tour but enters selection. Disabling barriers and selection mid-phase
  removes the wall and hides the bar without shortening the timer. Round and celebration bars also
  respond to live changes.

## Server procedure

Use the [isolated adapter procedure](event-decision-model.md#running-the-isolated-adapter-probe)
with both
clients. [ModeScenario](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/steal/runtime/ModeScenario.kt)
runs the registered gameplay listeners, real player operations and manual logical ticks. It provides
temporary sessions, ability switches, empty job services and a rest observer. The clients occupy
separate regions for the mining checks, then share one region for mode effects. The probe verifies
ownership before touching either player. Production Folia support remains gated on cross-region
gameplay and full plugin integration.

Paper 26.3 build 273 and Folia 26.3 build 30 both reported MODE MATRIX PASS, RESPAWN PASS, LIFECYCLE
PASS and OWNERSHIP PASS with two protocol clients. On Folia neither initial location owned the
other. The clean Gradle 9.9.3 build ran 213 tests across the active projects with zero failures,
errors or skips.
