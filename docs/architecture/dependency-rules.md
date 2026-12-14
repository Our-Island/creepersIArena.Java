# Dependencies and packaging

Follow the [module table](module-boundaries.md). Use api for types in public signatures,
implementation for private dependencies and compileOnly for the server-provided Paper API. Limit the
SDK main runtime classpath to the JDK and Kotlin standard library. Game-runtime may also use
coroutines-core and the SLF4J API. Keep Bukkit, Paper, plugin entry points and scheduler
implementations out of both modules. Only paper-adapter may call platform schedulers directly.

Assemble dependencies explicitly in paper-plugin. Avoid cycles and DI containers. Extensions share
host API, standard library and coroutine classes. Put Java processors, KSP and shared metadata tools
on processor configurations only. Align the loader and compiler with the version catalog and supply
coroutines explicitly.

Embed Default Content as META-INF/cia/bundled-extensions/cia-default-content.cia.jar. Keep it
separate from host classes. At startup, record the extracted hash and load it through the extension
system.

## Logging

Paper supplies SLF4J and the logging backend. Declare slf4j-api as compileOnlyApi where a public
signature exposes Logger. Keep logging libraries out of the plugin, extensions and probe JARs. The
bootstrap context supplies a ComponentLogger. After plugin creation, pass the plugin's SLF4J logger
to host services, including LogicalClock and GameSessionManager. Use placeholders for values and
pass exceptions as the final argument. Keep JUL limited to required platform signatures such as JDBC
DataSource.getParentLogger(). Use SLF4J NOPLogger in isolated tests that do not need diagnostic
output.

## Verification

The paper-plugin verifyPluginJar task locates the plugin, bootstrapper and loader classes declared
in paper-plugin.yml. It checks for the session runtime, coordinator and extension runtime, rejects
retired game types and compares the sole nested extension byte for byte with the Default Content
artifact. The extension packages its own classes under defaultcontent. The production descriptor
must omit the Folia flag until the integration matrix passes.

Gradle checks must cover project dependencies, cycles, public ABI and production bytecode, including
Kotlin properties and method references. CI must compile both examples, compare descriptors, inspect
the JAR for duplicate classes and run the plugin on 26.3. A local build alone cannot authorize a
toolchain change.
