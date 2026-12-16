# Extension API v2

The Kotlin
[SPI](../../cia-sdk/src/main/kotlin/top/ourisland/creepersiarena/extension/api/Extension.kt)
supports direct Java implementation. ICiaExtension is a public no-argument ServiceLoader provider.
Its onLoad returns ExtensionDefinition, onEnable prepares content and onDisable cleans up while the
context remains valid. Recompile providers for api-version 2. Production rejects incompatible
descriptors before instantiation.

Use interfaces, UUID records, immutable collections, explicit nullability and CompletionStage in
Java. Keep suspend, Continuation, Kotlin function types, value classes, Flow, channels and coroutine
scopes out of the Java
SPI. [Kotlin adapters](../../cia-sdk/src/kotlinSupport/kotlin/top/ourisland/creepersiarena/kotlin/api/Adapters.kt)
wrap the same session. Callers close subscriptions. Extensions register resources through
context.own. Domain state must remain independent of class loaders and host implementations.

## Loading and publication

1. Scan .cia.jar files and read cia-extension.yml. Validate id, namespace, name, version, main,
   api-version, cia-version, authors, dependencies.required, dependencies.optional, load.order and
   service entry uniqueness. Reject cycles and missing required dependencies. Honor dependencies
   first and preserve original load order and tie breaking.
2. Share host API classes and isolate each extension in its own loader. JSR-269 and KSP share
   validation and serialization. Emit the same descriptor and
   META-INF/services/top.ourisland.creepersiarena.extension.api.ICiaExtension. Process symbols at
   build time and evaluate the DSL at runtime. Check normalized output against a shared fixture.
3. Limit onLoad to definitions and resource requests. Each
   [transaction](../../cia-runtime/src/main/kotlin/top/ourisland/creepersiarena/extension/runtime/ExtensionRegistry.kt)
   reserves its namespace exclusively. Stage immutable candidates and collect all violations.
   Require successful validation against the current registry revision. Revalidate after conflicts.
4. Publish definitions and handlers together after all enables and task starts succeed. On failure
   disable the partially enabled provider and close resources in reverse order. Committed database
   migrations require separate handling.
5. Build, embed, extract and discover Default Content through the same loading path. Preserve
   missing-key YAML merges, standalone file installation and language resource merging.

## Phase 6 verification

[ExtensionRuntime](../../cia-runtime/src/main/kotlin/top/ourisland/creepersiarena/extension/runtime/ExtensionRuntime.kt)
owns production descriptor validation, dependency traversal and provider loading. Supply the
extensions directory to load and the extension-data root to the constructor. The host creates a
folder per extension ID. A provider reads its own JAR through context.openResource and closes the
stream. Local reads bypass URL caching so replacing a JAR at the same path takes effect.

The registry serializes activation and publishes one revision for the entire discovery batch. It
validates all definitions before enabling any provider. Enable callbacks can resolve services
prepared by earlier providers in dependency order. External readers see the previous revision until
every enable callback and task startup succeeds. A failure releases staged registrations in reverse
order without publishing their services, modes or listeners. RegistrationTest covers both successful
service lookup and failure of a dependent during enable.

The registration retains the modes, effect bindings, services, listeners, tasks and closeable
resources for teardown. Each binding declares its effect class. Declare the effect types a mode
requires in requiredEffects. The host checks these before enable. Provider callbacks run with the
provider's context class loader. The returned stage must cover the entire lifetime of the work.

ExtensionDiscoveryTest covers dependency order, missing dependencies, cycles, incompatible versions,
duplicate namespace claims and batch rollback. ExtensionRuntimeTest loads both generated JARs in
turn at the same path. It checks the provider entry, compares normalized YAML with one expected
descriptor, starts a session and runs a skill through its effect and acknowledgement. Unload ends
the session and prevents further local resource lookup through the closed loader.
ExtensionLoadingTest and RegistrationTest exercise cancellation, timeout, aggregate validation, task
startup failure, reverse cleanup, namespace reuse and builder isolation.

## Production registration

During onLoad, obtain PaperContent from ExtensionContext.requireService if the extension needs
Paper. Declare resource paths in ExtensionDefinition and request installation with resource. Use
COPY_IF_MISSING for standalone files, MERGE_YAML for missing configuration keys and MERGE_PROPERTIES
for missing translations. The plugin validates the source paths and discovers annotated components
before installing any requested files. ContentResourcesTest verifies the three policies and rejects
targets outside the plugin directory. Enable callbacks can request listeners through
PaperContent.listen. The host registers them after successful activation and releases them on
unload. The extension runtime has no Paper API dependency.

On 2026-12-14 Paper 26.3 build 273 and Folia 26.3 build 30 each loaded Default Content with the Java
and Kotlin examples in separate runs. Both examples own the same namespace and ID. The extension
dump reported seven jobs, 21 skills, two modes, seven listeners and six resources for Default
Content. Each example published one job, one skill and one mode in the v2 registry. The examples
exercise registration. The live game still selects the annotated built-in modes.

A disposable dependent provider threw during onEnable on both servers. The plugin stayed unavailable
and the provider recorded load, enable, disable and release in that order. On the next startup
without the injected failure all three providers enabled, two reloads completed, and shutdown
recorded the same cleanup order. A failed discovery batch prevents startup, so extension diagnostics
are available only for a successfully published batch.

## Unloading

During plugin shutdown, the runtime waits up to ten seconds for the coordinator to stop sessions.
The host resets active mutations while their providers are still registered, even when session
cleanup fails. The runtime then unloads providers in reverse dependency order. The session timeout
is separate from each provider's drain timeout.

The host registers each Paper listener and registry cleanup as a separate owned resource. A failing
unregister operation is reported with the other cleanup failures. It cannot skip the remaining
registry removals or the removal of the host's registration record.

Withdraw the owner from the published revision before stopping its sessions and subscriptions.
Cancel started tasks in reverse order and await their completion and outstanding dispatches. The
drain has a ten-second timeout. Keep the namespace and loader reserved on timeout and retry after
work stops. Call onDisable while the context remains available, close owned resources in reverse
order, close the loader and release its namespace. A provider with a loaded required dependent
cannot unload first. A committed database operation retains its own transaction boundary.

## Connection data

Request SessionData from ExtensionContext.requireService. Create a typed key with a local path and a
boxed value class. Capture the Connection from current(playerId) when work starts and use that same
connection for the eventual write. A false result from put means that the connection or registration
retired. Passing null removes the key. clear(connection) removes only the calling registration's
values. A reconnect always creates an empty scope for that player. Reload retains data for existing
connections.

### Session cleanup

An extension can supply SessionCleanup in its ExtensionDefinition. The stage must finish after the
last resource for that session is released. The runtime first waits for the session's effect stages,
including effects whose callers have been cancelled. It retains the provider until cleanup finishes.
Battle uses this hook to hide the remaining per-player bars. The extension runtime tests suspend a
render and its cleanup separately while the provider unloads.

### Player mode discovery

Use the host's `PlayerModes.define` factory to register a mode that accepts the player lifecycle.
The extension registry publishes the owner index and the set of player mode IDs together. Command
completion reads this set. A standalone `GameModeDefinition` such as the counter in the example
extensions still supports direct session creation, but has no contract for login, disconnect, lobby
settings or player presentation. Listing an extension's definitions in diagnostics includes both
kinds of mode.
