# Modules and direct dependencies

Project names omit the cia- prefix. Packages start with top.ourisland.creepersiarena. Each row lists
all permitted direct project dependencies. The host supplies the Kotlin standard library.

| Project                  | Package and responsibilities                                                   | Allowed dependencies                                                               |
|--------------------------|--------------------------------------------------------------------------------|------------------------------------------------------------------------------------|
| game-api                 | game.api — IDs, definitions, commands, state, clocks and snapshots             | None                                                                               |
| game-runtime             | game.runtime — Sessions, actors, reducers, scopes and effects                  | game-api                                                                           |
| paper-api                | paper.api — Paper contracts and owner-bound registration                       | game-api, extension-api                                                            |
| paper-adapter            | paper.adapter — Paper and Folia schedulers, event bridges and effects          | game-api, game-runtime, paper-api                                                  |
| extension-api            | extension.api — SPI, metadata, ownership and service contracts                 | game-api                                                                           |
| extension-runtime        | extension.runtime — Discovery, class loading, transactions and unloading       | extension-api, game-api, game-runtime                                              |
| kotlin-api               | kotlin.api and content.dsl — Coroutine adapters and immutable content builders | extension-api, game-api                                                            |
| core                     | core — Configuration, persistence, economy, abilities, skills and game flow    | game-api, paper-api, extension-api, game-runtime, paper-adapter, extension-runtime |
| default-content          | defaultcontent — Modes, jobs, skills, items and default resources              | game-api, paper-api, extension-api, kotlin-api                                     |
| paper-plugin             | Bootstrap, commands, registration context and assembly                         | core, game-runtime, paper-adapter, extension-runtime                               |
| example-extension-java   | Java ServiceLoader example using JSR-269.                                      | extension-api                                                                      |
| example-extension-kotlin | Kotlin compilation example                                                     | extension-api, kotlin-api                                                          |

Split cia-api into domain, platform and extension contracts without a forwarding module. Keep
processors in build tooling. The Java and Kotlin examples replace the original example project.

Both v2 examples compile without Paper. Only the Kotlin example resolves coroutines. The processor
artifact from paper-api contains JSR-269 and KSP providers, shared component validation and a YAML
serializer. The Java example uses annotationProcessor. Default Content and the Kotlin example use
ksp. The plugin JAR check rejects both processor service entries and the processor classes.

The adapter probe uses the Default Content mode classes, its identity and loadout helpers, the
ModeScenario test fixture and Paper API test fixtures. Only the probe source set has these
dependencies. Neither the fixture nor the probe descriptor ships in the plugin.

## Production boundaries

Domain values such as bounds, currency amounts, skill types and mutation policies live in game-api.
The extension API adds registration ownership, descriptors, annotations, migration and wallet
services. PaperContent supplies the owner, plugin, resource requests, component discovery and
listeners to Paper extensions. The examples depend only on the platform-independent SPI and optional
Kotlin helpers.

The plugin scans bootstrap modules, binds commands and supplies scoped services. Extension runtime
handles dependency order, namespace claims, class loaders and rollback. The internal core.identity
package stays under the host's caller and class loader checks. Feature services receive registry
entries without importing bootstrap or command classes. The production plugin and the test probe
have separate descriptors and classpaths.

## Gameplay ownership

The extension registry publishes mode definitions. GameSessionManager owns the current session and
its mailbox. GameCoordinator manages connection lifetimes and replacements. Player rules consume
detached roster values. The Paper adapter schedules entity and region effects. Default Content reads
the snapshot through ActiveRoster. Only the plugin composition root supplies concrete services to
the extension host.
