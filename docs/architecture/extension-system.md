# Extension API v2

The Kotlin
[SPI](../../cia-extension-api/src/main/kotlin/top/ourisland/creepersiarena/extension/api/Extension.kt)
supports direct Java implementation. ICiaExtension is a public no-argument ServiceLoader provider.
Its onLoad returns ExtensionDefinition, onEnable activates committed content and onDisable cleans up
while the context remains valid. At cutover, require recompilation for api-version 2 and reject
incompatible descriptors before instantiation. Production still uses v1.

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
   build time and evaluate the DSL at runtime. Compare normalized example output in Phase 6.
3. Limit onLoad to definitions and resource requests. Each
   [transaction](../../cia-extension-runtime/src/main/kotlin/top/ourisland/creepersiarena/extension/runtime/Registration.kt)
   reserves its namespace exclusively. Stage immutable candidates and collect all violations.
   Require successful validation against the current registry revision. Revalidate after conflicts.
4. Publish registry, owner index and resource manifest as one revision. Register reversible handles
   for external operations and gate activation until registration completes. On enable failure,
   remove the owner and close resources in reverse order. Closing an uncommitted transaction rolls
   it back. OwnershipManifest alone owns committed resources. Committed database migrations require
   separate handling.
5. Build, embed, extract and discover Default Content through the same loading path. Preserve
   missing-key YAML merges, standalone file installation and language resource merging.

## Unloading

Enter UNLOADING in reverse dependency order and reject new registrations and tasks. End active
sessions belonging to the owner, then call onDisable with a valid context. Cancel child tasks and
wait within the timeout. Release listeners, commands, skills, abilities, registrations, services,
migration registrations and scheduled tasks in reverse order. Release the namespace and close the
loader last. Make cleanup idempotent. If tasks survive, isolate the owner, record tasks and stacks,
reserve the namespace and keep the loader open.
