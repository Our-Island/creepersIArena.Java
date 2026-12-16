package top.ourisland.creepersiarena.core.command

internal class CommandAccess(
    val ready: () -> Boolean,
    private val bindings: () -> CommandBindings,
) {

    fun current(): CommandBindings {
        check(ready()) { "Plugin is not ready" }
        return bindings()
    }

}
