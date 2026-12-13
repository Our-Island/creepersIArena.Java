# Modules and direct dependencies

Project names omit the cia- prefix. Packages start with top.ourisland.creepersiarena. Each row lists
all permitted direct project dependencies. The host supplies the Kotlin standard library.

| Project                  | Package and responsibilities                                                   | Allowed dependencies                                                               |
|--------------------------|--------------------------------------------------------------------------------|------------------------------------------------------------------------------------|
| game-api                 | game.api — IDs, definitions, commands, state, clocks and snapshots             | None                                                                               |
| game-runtime             | game.runtime — Sessions, actors, reducers, scopes and effects                  | game-api                                                                           |
| paper-api                | paper.api — Paper contracts, v1 entry point and context                        | game-api, extension-api                                                            |
| paper-adapter            | paper.adapter — Paper and Folia schedulers, event bridges and effects          | game-api, game-runtime, paper-api                                                  |
| extension-api            | extension.api — SPI, metadata, ownership and service contracts                 | game-api                                                                           |
| extension-runtime        | extension.runtime — Discovery, class loading, transactions and unloading       | extension-api, game-api, game-runtime, paper-api                                   |
| kotlin-api               | kotlin.api and content.dsl — Coroutine adapters and immutable content builders | extension-api, game-api                                                            |
| core                     | core — Configuration, persistence, economy, abilities, skills and game flow    | game-api, paper-api, extension-api, game-runtime, paper-adapter, extension-runtime |
| default-content          | defaultcontent — Modes, jobs, skills, items and default resources              | game-api, paper-api, extension-api, kotlin-api                                     |
| paper-plugin             | Bootstrap, commands, registration context and assembly                         | core, game-runtime, paper-adapter, extension-runtime                               |
| example-extension-java   | Pure v2 Java example. The separate legacy source set uses paper-api.           | extension-api                                                                      |
| example-extension-kotlin | Kotlin compilation example                                                     | extension-api, kotlin-api                                                          |

Split cia-api into domain, platform and extension contracts without a forwarding module. Keep
processors in build tooling. The Java and Kotlin examples replace the original example project.

Both v2 examples compile without Paper. Only the Kotlin example resolves coroutines. The processor
artifact from paper-api contains JSR-269 and KSP providers, shared component validation and a YAML
serializer. The Java main and legacy source sets select it through annotationProcessor. The Kotlin
example selects it through ksp. The plugin JAR check rejects both processor service entries and the
processor classes.

The adapter probe uses the Default Content mode classes, its identity and loadout helpers, the
ModeScenario test fixture and Paper API test fixtures. Only the probe source set has these
dependencies. Neither the fixture nor the probe descriptor ships in the plugin.

## Phase 5.5 boundaries

The v1 and v2 APIs retain their distinct package names. Domain values such as bounds, currency
amounts, skill types and mutation policies live in game-api. The extension API adds registration
ownership, descriptors, annotations, migration and wallet services. The v1 context still exposes
Paper objects, so it remains in paper-api. Extension runtime uses that API for v1 loading. The v2
samples depend only on the platform-independent SPI and optional Kotlin helpers.

The plugin scans bootstrap modules, binds commands and supplies the v1 context factory. Extension
runtime handles dependency order, namespace claims, class loaders and rollback. The internal
core.identity package stays under the host's caller and class loader checks. Feature services
receive registry entries without importing bootstrap or command classes. The production plugin and
the test probe have separate descriptors and classpaths.

## Later gameplay migration

Move GameManager responsibilities to the definition registry and session manager. Divide GameFlow
between core coordination, pure player decisions and platform effects. Core provides a read-only
session view, messaging and capability interfaces in place of direct access to GameManager, Msg and
internal services. Extensions must never look up implementation classes.
