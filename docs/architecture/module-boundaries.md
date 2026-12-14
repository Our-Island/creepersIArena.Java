# Modules and direct dependencies

Project names omit the cia- prefix. Packages start with top.ourisland.creepersiarena. Each row lists
all permitted direct project dependencies. The host supplies the Kotlin standard library.

| Project                  | Responsibilities                                          | Allowed main dependencies                                      |
|--------------------------|-----------------------------------------------------------|----------------------------------------------------------------|
| sdk                      | Game contracts and extension SPI                          | None                                                           |
| game-runtime             | Sessions, reducers and effects                            | sdk                                                            |
| paper-api                | Paper contracts and owner-bound registration              | sdk                                                            |
| paper-adapter            | Platform schedulers, event bridges and effects            | sdk, game-runtime, paper-api                                   |
| extension-runtime        | Discovery, loading, registration and unloading            | sdk, game-runtime                                              |
| core                     | Configuration, persistence, economy, skills and game flow | sdk, paper-api, game-runtime, paper-adapter, extension-runtime |
| default-content          | Modes, jobs, skills, items and resources                  | sdk, paper-api                                                 |
| paper-plugin             | Bootstrap, commands, context and assembly                 | core, game-runtime, paper-adapter, extension-runtime           |
| example-extension-java   | Java ServiceLoader example                                | sdk                                                            |
| example-extension-kotlin | Kotlin DSL example                                        | sdk with Kotlin support                                        |

## SDK consumers

Replace the former game and extension API dependencies with a single
`compileOnly(project(":cia-sdk"))`. Public package names stay unchanged. In Kotlin source, use
record properties such as `id.key`, `skill.slot` and `team.value`. Java keeps the corresponding
methods. Providers that previously used the Kotlin API add the optional output as well.

```kotlin
compileOnly(project(path = ":cia-sdk", configuration = "kotlinSupportElements"))
```

The main JAR carries neither the DSL nor coroutine adapters. The Kotlin support JAR brings
coroutines on the Kotlin compilation path. Both examples compile without Paper. The plugin assembles
both outputs once and the extension class loader shares those classes.

Select the SDK processor instead of the former Paper API processor. Include SDK main on the compiler
path. For javac use the following dependencies.

```kotlin
annotationProcessor(project(":cia-sdk"))
annotationProcessor(project(path = ":cia-sdk", configuration = "metadataProcessor"))
```

For Kotlin use the KSP plugin and the following dependencies.

```kotlin
ksp(project(":cia-sdk"))
ksp(project(path = ":cia-sdk", configuration = "metadataProcessor"))
```

Both front ends use the same component validation, descriptor serializer and service writer. The
compiler supplies the KSP API. The plugin excludes both processor service entries and all processor
classes. The game runtime test source set exercises clock adapters against LogicalClock. The
extension runtime tests consume Kotlin support and independent non-transitive example JARs.

The adapter probe uses the Default Content mode classes, its identity and loadout helpers, the
ModeScenario test fixture and Paper API test fixtures. Only the probe source set has these
dependencies. Neither the fixture nor the probe descriptor ships in the plugin.

## Production boundaries

Domain values such as bounds, currency amounts, skill types and mutation policies live in SDK main.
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
