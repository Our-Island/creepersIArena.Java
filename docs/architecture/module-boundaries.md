# Modules and direct dependencies

Project names omit the cia- prefix. Packages start with top.ourisland.creepersiarena. Each row lists
all permitted direct project dependencies. The host supplies the Kotlin standard library.

| Project                  | Package and responsibilities                                                             | Allowed dependencies                                                               |
|--------------------------|------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------|
| game-api                 | game.api — IDs, definitions, commands, state, clocks and snapshots                       | None                                                                               |
| game-runtime             | game.runtime — Sessions, actors, reducers, scopes and effects                            | game-api                                                                           |
| paper-api                | paper.api — Scheduling, events and world operations                                      | game-api                                                                           |
| paper-adapter            | paper.adapter — Paper and Folia schedulers, event bridges and effects                    | game-api, game-runtime, paper-api                                                  |
| extension-api            | extension.api — Public SPI, resources, descriptors and registration definitions          | game-api, paper-api                                                                |
| extension-runtime        | extension.runtime — Discovery, class loading, transactions and unloading                 | extension-api, game-api, game-runtime, paper-api                                   |
| kotlin-api               | kotlin.api — Coroutine and Flow adapters                                                 | extension-api, game-api                                                            |
| content-dsl              | content.dsl — Declarative content builders                                               | kotlin-api, extension-api, game-api, paper-api                                     |
| core                     | core — Configuration, persistence, economy, abilities, skills, commands and coordination | game-api, paper-api, extension-api, game-runtime, paper-adapter, extension-runtime |
| default-content          | defaultcontent — Modes, jobs, skills, items and default resources                        | game-api, paper-api, extension-api, kotlin-api, content-dsl                        |
| paper-plugin             | Bootstrap, loading, assembly and extraction                                              | core, game-runtime, paper-adapter, extension-runtime                               |
| example-extension-java   | Java compilation example                                                                 | extension-api, paper-api                                                           |
| example-extension-kotlin | Kotlin compilation example                                                               | extension-api, kotlin-api, content-dsl                                             |

Split cia-api into domain, platform and extension contracts without a forwarding module. Keep
processors in build tooling. The Java and Kotlin examples replace the original example project.

Move GameManager responsibilities to the definition registry and session manager. Divide GameFlow
between core coordination, pure player decisions and platform effects. Core provides a read-only
session view, messaging and capability interfaces in place of direct access to GameManager, Msg and
internal services. Extensions must never look up implementation classes.
