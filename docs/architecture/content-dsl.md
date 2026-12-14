# Declarative content

The
[DSL](../../cia-sdk/src/kotlinSupport/kotlin/top/ourisland/creepersiarena/content/dsl/Content.kt),
[Kotlin example](../../cia-example-extension-kotlin/src/main/kotlin/example/KotlinExample.kt)
and [Java example](../../cia-example-extension-java/src/main/java/example/JavaExample.java)
produce ExtensionDefinition values. Builders construct candidates without registering, launching
tasks, reading worlds or capturing Player objects. Limit mutation to one build and copy collections
before returning. Factories and executors must keep per-session state separate.

| Priority    | Scope                                                      | Constraints                                                                                                                                                                  |
|-------------|------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| P0          | Extension, Content, Skill                                  | Use the host-issued namespace, local path, trigger, cooldown unit and command factory. Convert GameTicks using the skill clock and preserve existing cooldowns.              |
| P1          | Job, Item, Equipment, Game Mode                            | Jobs reference skills and equipment templates. Modes reference factories. Store immutable material keys, amounts and metadata. Instantiate items on the player owner thread. |
| Conditional | Phases, configuration schemas, event and coroutine helpers | Require demonstrated repetition. Keep event priorities, threads and lifetimes explicit.                                                                                      |
| Excluded    | Commands, message UI and arena languages                   | Keep Brigadier, Adventure, MiniMessage and administrator YAML.                                                                                                               |

Validate Java definitions and Kotlin DSL output together. Report duplicate IDs and service keys,
reserved or foreign namespaces, missing dependencies, invalid job and skill references, slot
conflicts, invalid durations and cooldowns, missing item templates and resources, and invalid
defaults. Sort errors by definition path and reason. Block publication on any error.

Skill triggers belong to definitions. Remaining cooldown belongs to player participation. The active
instance owns timers and display entities.

## Current builders

Use job with SkillSlot and ItemTemplate values, mode with a session factory, and skill with an
optional owning job. Declare required effects separately from their typed handlers. Declare a local
resource by its relative JAR path. An integer setting has an inclusive range and a default. The host
checks references, hotbar and equipment slots, item key syntax and amounts, resource existence,
setting bounds and handler ownership together before enable.

Use ExtensionContext.launchOnEnable for cancellable Kotlin work. Register resources with own and
return a completion stage from Java tasks that completes after cleanup. Keep world operations on the
appropriate Paper owner.
