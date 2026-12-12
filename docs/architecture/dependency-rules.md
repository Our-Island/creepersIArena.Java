# Dependencies and packaging

Follow the [module table](module-boundaries.md). Use api for types in public signatures,
implementation for private dependencies and compileOnly for the server-provided Paper API. Limit
game-api to the JDK and Kotlin standard library. Game-runtime may also use coroutines-core. Keep
Bukkit, Paper, plugin entry points and scheduler implementations out of both modules. Only
paper-adapter may call platform schedulers directly.

Assemble dependencies explicitly in paper-plugin. Avoid cycles and DI containers. Extensions share
host API, standard library and coroutine classes. Put Java processors, KSP and shared metadata tools
on processor configurations only. Align the loader and compiler with the version catalog and supply
coroutines explicitly.

Embed Default Content as META-INF/cia/bundled-extensions/cia-default-content.cia.jar. Keep it
separate from host classes. At startup, record the extracted hash and load it through the extension
system.

## Verification

Gradle checks must cover project dependencies, cycles, public ABI and production bytecode, including
Kotlin properties and method references. CI must compile both examples, compare descriptors, inspect
the JAR for duplicate classes and run the plugin on 26.3. A local build alone cannot authorize a
toolchain change.
