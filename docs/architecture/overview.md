# Architecture contracts for Paper and Folia 26.3

The plugin has one production entry point. The Kotlin runtime exposes the same definitions,
registration transactions and sessions to Java and Kotlin extensions. PluginBootstrap installs one
GameCoordinator and GameSessionManager for the production roster and all mode definitions. See
the [host lifecycle](host-lifecycle.md) for admission, reload and shutdown order.
The [candidate parity report](feature-parity.md#phase-11-candidate) tracks release readiness.

| Area       | Contracts                                                                                                                                             |
|------------|-------------------------------------------------------------------------------------------------------------------------------------------------------|
| Build      | [Modules](module-boundaries.md), [dependency checks](dependency-rules.md)                                                                             |
| Runtime    | [Commands](game-runtime.md), [sessions](game-lifecycle.md), [players](player-lifecycle.md), [clocks](game-clock.md), [coroutines](coroutine-model.md) |
| Platform   | [Thread ownership](folia-threading-model.md), [event decisions](event-decision-model.md)                                                              |
| Extensions | [SPI and registration](extension-system.md), [content DSL](content-dsl.md)                                                                            |
| Storage    | [Schema and migration](database-target-schema.md)                                                                                                     |
| Governance | [Decisions](../decisions/README.md), [working rules](../../AGENTS.md)                                                                                 |

See [feature behavior and verification](feature-parity.md) for the service boundaries and tests.

## Contract review

The original plan approved ADR-001 through ADR-007. Later proposals still need maintainer review.
For each change, identify callers, explain the replacement and update examples and parity evidence.

Build with JDK 25, Gradle 9.9.4, Kotlin 2.4.21 and coroutines 1.11.0.
The [Java example](../../cia-example-extension-java)
and [Kotlin example](../../cia-example-extension-kotlin) define equivalent skills and counter modes.
Check initial state, accepted and unknown commands and previously published snapshots. Java callers
need only public JVM contracts.

Before release, verify real event ordering, thread ownership throughout the plugin on Folia and
migrations on all four database engines. The isolated probe exercises scheduling,
the [Battle and Steal scenarios](mode-parity.md) and the [player lifecycle](player-lifecycle.md).
The Folia respawn path still needs a first-location parity check before production support.
