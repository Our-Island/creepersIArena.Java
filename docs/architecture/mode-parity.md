# Battle and Steal parity on 26.3

## Production Folia gate

Keep production Folia support blocked. The production JAR check rejects a Folia declaration. The
isolated probe and the integration candidate are for rehearsal only. Preserve synchronous target
selection and skill rejection on Paper until the cross-region design is approved.

| Operation                             | Decision required before enabling Folia                                                                                                                                                |
|---------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Blood Blink                           | Inspect feet, head and supporting blocks on their region owners. Preserve the farthest safe destination and the original activation tick.                                              |
| Shadowstep                            | Replace the world-wide arrow scan with owner-maintained candidates. Preserve the shooter mark, spectral flag, 40-block limit and nearest eligible arrow.                               |
| Combat and delayed skills             | Resolve attacker and target ownership again after scheduling. Preserve immediate cancellation, damage attribution, attack ordering and no cooldown on rejection.                       |
| Particle preview and accelerated time | Gather audiences on player owners, change world time on the correct owner and retire pending work on disable. Preserve cadence and the distinction between physical and logical ticks. |
| Native respawn                        | Capture the first location sent to the client. A later transfer from world spawn cannot establish parity.                                                                              |

Review the design with separate regions, a retiring target, reconnects and rotation during pending
work. Decide how to handle stale snapshots and cross-owner timing before changing selection or
cooldown semantics. Retain the original synchronous decisions until then.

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

### Changes to verify after the session cutover

The table above describes the baseline. PlayerEvents now accepts deaths at NORMAL. Battle credit and
Steal elimination run in the session's death transition. The Battle MONITOR listener still arms
recovery. A new MONITOR quit listener cancels that player's recovery. Compare kill credit,
cancellation, mining eligibility and recovery timing across the two event sequences before accepting
parity. In particular, check a mining attempt between the native death event and publication of the
next roster.

Steal tracks the player object that received each bar. Reconnecting with the same UUID requires a
fresh bar even if no frame observed the disconnect. Rendering waits for all tracked region and
entity operations, including work registered by their callbacks. The first failure is retained until
the batch settles, including immediate rejection.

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

Battle records a valid kill before delivering feedback. ModeScenario makes delivery throw once,
observes the original error and requires the next tick to report the target reached. Disabling
feedback for another kill must leave the one-time announcement suppressed. The production replay
separately checks successful delivery to the killer only.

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

[ModeScenarioInputs](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/steal/scenario/ModeScenarioInputs.kt)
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
clients. [ModeScenario](../../cia-default-content/src/test/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/steal/scenario/ModeScenario.kt)
runs the registered gameplay listeners, real player operations and manual logical ticks. It provides
a synchronous driver for SessionPlayerModes, ability switches, empty job services and a rest
observer. It invokes the production reducer directly on the shared owner. The probe therefore does
not cover mailbox pressure or asynchronous dispatch between regions. The clients occupy separate
regions for the mining checks, then share one region for mode effects. The probe verifies ownership
before touching either player. Production Folia support remains gated on cross-region gameplay and
full plugin integration.

The following results predate the session cutover. The migrated scenario has compiled but has yet to
run on either server.

Paper 26.3 build 273 and Folia 26.3 build 30 both reported MODE MATRIX PASS, RESPAWN PASS, LIFECYCLE
PASS and OWNERSHIP PASS with two protocol clients. On Folia neither initial location owned the
other. The clean Gradle 9.9.3 build ran 213 tests across the active projects with zero failures,
errors or skips.

## Full plugin integration rehearsal

Build the production jar and the separate test artifact with
`./gradlew clean build :cia-paper-plugin:foliaCandidate :cia-paper-adapter:probeJar --no-build-cache`.
Use the production jar on Paper and only
`cia-paper-plugin/build/integration/folia/cia-folia-test.jar` on a disposable Folia server. The
candidate task compares every file with the production jar and allows one added line in
`paper-plugin.yml`. The probe runs separately.

On 2026-12-14 two protocol clients joined the embedded Steal mode on Paper 26.3 and Folia 26.3. The
disposable configuration used a three-second countdown, two five-second rounds, a winning score of
two and a Battle progress target of 100. The second run moved the blue team spawns roughly 8,000
blocks along both horizontal axes, leaving the tour and objectives in place. Client teleport packets
confirmed the separate destinations on both engines. After Steal, the operator selected Battle, both
clients joined and one dealt lethal damage to the other. The operator reloaded twice before both
clients disconnected and the server stopped.

The first Folia attempt exposed global access to blocks, potions, fireworks and entity cleanup.
Scheduling only the mutations then let spectator and job prompts overtake tour messages. After
scheduling the corresponding player transitions, both layouts on both engines matched the Paper
reference for the 48 extracted Steal message fragments per team, the 3/2/1 countdown, two horns and
three final celebration updates per client. Only the attacker received Battle progress. Both
received map completion and each server logged one rotation and a clean shutdown.

A second scenario killed a player during Battle rotation, rejoined both players and applied lethal
environmental damage to one player in the new arena. Both servers returned both players to the hub
after the first death. On the second death, each client trace showed the death lobby, health
increasing from 4 to 20 in steps of 2 and a transfer back into the arena. Folia also sent a world
spawn position before the lobby transfer. See [respawn ordering](player-lifecycle.md).

The operator triggered accelerated time with a disposable duration of 70 ticks and global tick rate
changes disabled. Both instances reported an active mutation with 70 ticks remaining, then an
inactive mutation with zero remaining. Kicking one player produced exactly one KICK detach in each
log. The other player quit normally.

The clients did not mine an objective during this run. The isolated probe covers mining decisions.
Full plugin verification of skill triggers, resting regeneration, global tick rate changes and the
first Folia respawn location remains open. These runs used the v2 extension loader with the original
session host.

### Isolated session host replay

A disposable startup module left the original host idle and drove the session coordinator directly
on Paper and Folia. Both clients on each server saw 47 Steal fragments in reference order. Direct
joins bypassed the command acknowledgement that accounts for the 48th fragment in the production
replay. Both runs included the 3/2/1 countdown, two horns and three final celebration updates. A
synthetic Battle death input produced attacker-only progress, map completion for both clients and
rotation back to the hub. This exercise bypassed Bukkit death events and production command routing.
It predates the mining roster changes.

### Production cutover status

The bootstrap now starts the configured player mode through the coordinator. The logical clock,
connection events, admin switches and player commands use that session. The preceding traces predate
this change. Lobby interactions, skills, regeneration, attribution and the mode listeners now
consume roster snapshots. Only the session reducer changes participation or score. Production
compilation alone provides no gameplay evidence for these changes.
