# Synchronous events and serialized commands

## Event decisions

PaperEventBridge evaluates read-only decisions from one immutable snapshot. HIGH skips cancelled
damage and preserves friendly-fire cancellation. Resolve projectile ownership from captured IDs. A
deferred command cannot authorize a world write that already happened.

## Steal mining

The production StealGameplayListener and the isolated probe inherit the same
[break handler](../../cia-default-content/src/main/kotlin/top/ourisland/creepersiarena/defaultcontent/game/mode/steal/runtime/mining/StealMiningListener.kt).
HIGHEST skips cancelled events. Production ignores players outside the active game. An in-game break
is cancelled even outside the playing phase. Only a configured redstone target suppresses drops and
experience. The LOWEST main-hand interaction continues to check the ready button first and uses the
same mining operation for a left click. It still receives cancelled events.

Each playing phase has a separate MiningRound. A short synchronized operation verifies the round is
open, checks the exact miner instance, team, cooldown and pending coordinate, then credits one point
and starts the cooldown. No world access, feedback or actor wait occurs inside that operation. Death
and departure revoke the miner. The block owner checks the material and performs feedback, rest
interruption, AIR replacement and sound in that order. The claim stays pending until the handler
exits, including during reentrant events. A fresh ore at the same location may be mined later. If
feedback or removal throws, keep the earlier score, report the failure and exclude the coordinate
until the next round.

MiningRound.advance ticks cooldowns, checks the target and closes admission on a terminal tick under
one lock. StealReducer defers the result until the last claim closes. Each event captures a single
view containing both the phase and its mining round. The probe submits observations to the actor to
check mailbox ordering. A receipt cannot veto or duplicate an already committed score.
MiningRoundTest races two claimants and separately races a claim with retirement and phase end. It
covers replaced miners and failure after commitment.

## Running the isolated adapter probe

Build with `./gradlew :cia-paper-adapter:probeJar`. Install only the classifier JAR ending in
`-probe.jar` in a new disposable server. Use `-Dcia.disposableWorld=true` before `-jar`. The probe
changes blocks, spawns entities and may replace inventory contents. Never run it in a persistent
server. The production plugin does not include this source set or its descriptor.

The [probe](../../cia-paper-adapter/src/probe/kotlin/OwnershipProbe.kt) uses the session actor and
PaperEventBridge. It dispatches synthetic PvP and break events on two owning regions. A MONITOR
listener checks that the block is already AIR. The probe checks projectile attribution, two
competing commands for one coordinate, rejection after replacement and entity retirement.

With `-Dcia.probePlayers=true`, connect exactly two test clients on startup. After the separate
region checks they meet on one owner for [mode scenarios](mode-parity.md). Require
`MODE MATRIX PASS`, then wait for `PLAYERS READY` after the lifecycle checks. Disconnect both and
require `OWNERSHIP PASS` after retirement of their pending tasks. Check both ownership log lines and
inspect the server log for errors. The probe supplies its own game lookup and feedback. It does not
install the production plugin.

### Verification on 26.3

| Server          | Other location owned at x=0 and x=8192 | Probe with two protocol clients |
|-----------------|----------------------------------------|---------------------------------|
| Paper build 273 | true, true                             | Passed                          |
| Folia build 30  | false, false                           | Passed                          |

Both clients joined through the server protocol. The probe sent each to a separate destination,
checked three apples in slot zero, sent a message and waited for disconnect. Both outstanding entity
tasks retired. PvP and break events were synthetic. The host registered ordinary listeners with
their original priorities and cancellation flags. Each simulated mining attempt reentered the
handler on the same coordinate before removal. The second attempt left the block intact. The two
connected players exercised a pre-cancelled event, blue mining, defending and cooldown rejection.
Only one point was awarded in that round. The subsequent mode scenarios use separate rounds and the
production Battle and Steal listeners. Full plugin support on Folia still requires the production
integration gate.

## Player event verification

PlayerConnections observes join, kick and quit at MONITOR with the existing cancellation flags.
Login runs on the next entity tick. Departure uses the original connection and retains the first
reason. PlayerEvents observes damage at NORMAL with ignoreCancelled enabled. Death and respawn use
NORMAL with the default cancellation flag. The isolated probe exercises actual client death and
respawn. Require RESPAWN PASS and LIFECYCLE PASS before PLAYERS READY. Check the
[Folia first-location difference](player-lifecycle.md#folia-first-respawn-location) separately.
