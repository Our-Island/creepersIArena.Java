# Extension API v2

The Kotlin
[SPI](../../cia-extension-api/src/main/kotlin/top/ourisland/creepersiarena/extension/api/Extension.kt)
supports direct Java implementation. ICiaExtension is a public no-argument ServiceLoader provider.
Its onLoad returns ExtensionDefinition, onEnable prepares content and onDisable cleans up while the
context remains valid. At cutover, require recompilation for api-version 2 and reject incompatible
descriptors before instantiation. Production still uses v1.

Use interfaces, UUID records, immutable collections, explicit nullability and CompletionStage in
Java. Keep suspend, Continuation, Kotlin function types, value classes, Flow, channels and coroutine
scopes out of the Java
SPI. [Kotlin adapters](../../cia-kotlin-api/src/main/kotlin/top/ourisland/creepersiarena/kotlin/api/Adapters.kt)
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
   [transaction](../../cia-extension-runtime/src/main/kotlin/top/ourisland/creepersiarena/extension/runtime/Registration.kt)
   reserves its namespace exclusively. Stage immutable candidates and collect all violations.
   Require successful validation against the current registry revision. Revalidate after conflicts.
4. Publish definitions and handlers together after onEnable succeeds. On failure disable the
   partially enabled provider and close resources in reverse order. Committed database migrations
   require separate handling.
5. Build, embed, extract and discover Default Content through the same loading path. Preserve
   missing-key YAML merges, standalone file installation and language resource merging.

## Phase 6 verification

[ExtensionRuntime](../../cia-extension-runtime/src/main/kotlin/top/ourisland/creepersiarena/extension/runtime/ExtensionRuntime.kt)
uses the same descriptor reader, version rules and dependency traversal as the production loader.
Supply the extensions directory to load and the extension-data root to the constructor. The host
creates a folder per extension ID. A provider reads its own JAR through context.openResource and
closes the stream. Local reads bypass URL caching so replacing a JAR at the same path takes effect.

The registry serializes activation and publishes a single revision per owner. The registration
retains the modes, effect bindings, services, listeners, tasks and closeable resources for teardown.
Each binding declares its effect class. Declare the effect types a mode requires in requiredEffects.
The host checks these before enable. Provider callbacks run with the provider's context class
loader. The returned stage must cover the entire lifetime of the work.

ExtensionDiscoveryTest covers dependency order, missing dependencies, cycles, incompatible versions,
duplicate namespace claims and batch rollback. ExtensionRuntimeTest loads both generated JARs in
turn at the same path. It checks the provider entry, compares normalized YAML with one expected
descriptor, starts a session and runs a skill through its effect and acknowledgement. Unload ends
the session and prevents further local resource lookup through the closed loader.
ExtensionLoadingTest and RegistrationTest exercise cancellation, timeout, aggregate validation, task
startup failure, reverse cleanup, namespace reuse and builder isolation.

The production v1 loader receives its context factory from the plugin. CiaExtensionManagerTest
compiles disposable extensions, exercises discovery and lifecycle callbacks, and forces a failed
enable. It checks that rollback closes the old loader and that the same namespace can be loaded and
enabled again. The production Paper smoke test starts all 23 modules with bundled Default Content,
joins two clients and verifies Battle scoring and arena rotation.

## Unloading

Withdraw the owner from the published revision before stopping its sessions and subscriptions.
Cancel started tasks in reverse order and await their completion and outstanding dispatches. The
drain has a ten-second timeout. Keep the namespace and loader reserved on timeout and retry after
work stops. Call onDisable while the context remains available, close owned resources in reverse
order, close the loader and release its namespace. A provider with a loaded required dependent
cannot unload first. A committed database operation retains its own transaction boundary.
