# Modules and direct dependencies

Project names omit the cia- prefix. Packages start with top.ourisland.creepersiarena. Each row lists
all permitted direct project dependencies. The host supplies the Kotlin standard library.

| Project                  | Responsibilities                                        | Allowed main dependencies              |
|--------------------------|---------------------------------------------------------|----------------------------------------|
| sdk                      | Game contracts and extension SPI                        | None                                   |
| runtime                  | Sessions, effects and extension hosting                 | sdk                                    |
| paper-api                | Paper contracts and owner-bound registration            | sdk                                    |
| paper-adapter            | Platform schedulers, event bridges and effects          | sdk, runtime, paper-api                |
| default-content          | Modes, jobs, skills, items and resources                | sdk, paper-api                         |
| paper-plugin             | Lifecycle, commands, gameplay, persistence and assembly | sdk, paper-api, runtime, paper-adapter |
| example-extension-java   | Java ServiceLoader example                              | sdk                                    |
| example-extension-kotlin | Kotlin DSL example                                      | sdk with Kotlin support                |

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
classes. The runtime test source set exercises clock adapters against LogicalClock and loads both
independent example JARs as non-transitive inputs. Game logic depends on SDK contracts. The
extension host may use game runtime classes. The reverse dependency is forbidden.

The adapter probe uses the Default Content mode classes, its identity and loadout helpers, the
ModeScenario test fixture and Paper API test fixtures. Only the probe source set has these
dependencies. Paper is compile-only for the fixtures and the probe. Each consuming test suite that
needs Paper provides its own runtime dependency. Neither the fixture nor the probe descriptor ships
in the plugin.

## Production boundaries

Domain values such as bounds, currency amounts, skill types and mutation policies live in SDK main.
The extension API adds registration ownership, descriptors, annotations, migration and wallet
services. PaperContent supplies the owner, plugin, resource requests, component discovery and
listeners to Paper extensions. The examples depend only on the platform-independent SPI and optional
Kotlin helpers.

PluginBootstrap owns the [host lifecycle](host-lifecycle.md). Features constructs the gameplay
services and passes typed dependencies to commands. Only external providers use class-keyed service
resolution. DatabaseWorkers belongs to plugin persistence. The adapter schedules Paper operations
and has no dependency on plugin storage. Extension runtime handles dependency order, namespace
claims, class loaders and rollback. The internal core.identity package stays under the host's caller
and class loader checks. Feature services receive registry entries without importing bootstrap or
command classes. The production plugin and the test probe have separate descriptors and classpaths.

## Gameplay ownership

The extension registry publishes mode definitions. GameSessionManager owns the current session and
its mailbox. GameCoordinator manages connection lifetimes and replacements. Player rules consume
detached roster values. The Paper adapter schedules entity and region effects. Default Content reads
the snapshot through ActiveRoster. Only the plugin composition root supplies concrete services to
the extension host.

## Default Content

Default Content is a separate v2 provider. Compile it against the SDK and Paper API. Both modes keep
state transitions and scoring in their respective `rules` packages. The corresponding
`paper` packages own listeners, world operations and presentation. Mode factories read configuration
once per session. Acquire SessionSettings and LobbyKits in `onEnable` after the host has published
feature services. Rules receive values and detached points. The Steal scenario in the test source
set is also a probe input.

The host inventories two kinds of content per registration owner. Paper classes supply job
equipment, triggers and live skill executors. Portable definitions supply templates and command
factories. Only the Paper catalog feeds live job selection and the skill hotbar. Diagnostics show
both origins alongside the aggregate registration lists. Matching IDs across origins remain
independent. Each registry validates duplicates within its own scope.

Discovery sorts class names before instantiation and registers jobs before skills. Keep Avenger
first for the default fallback. Preserve skill order within each job independently of slot numbers.
The service entry and descriptor come from KSP. The plugin embeds the standalone archive at
`META-INF/cia/bundled-extensions/cia-default-content.cia.jar`.

The loader and the Java consumer example are the only Java sources. CI checks every tracked Java
path. See [ADR-008](../decisions/ADR-008.md#normalized-sdk-and-paper-values) for construction of
normalized SDK and Paper values.
