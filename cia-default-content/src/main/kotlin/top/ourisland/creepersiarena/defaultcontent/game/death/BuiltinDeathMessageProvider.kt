package top.ourisland.creepersiarena.defaultcontent.game.death

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import top.ourisland.creepersiarena.api.game.death.DeathResult
import top.ourisland.creepersiarena.api.game.death.IDeathMessageProvider

internal class BuiltinDeathMessageProvider(
    private val catalog: BuiltinDeathMessageCatalog
) : IDeathMessageProvider {

    override fun buildMessage(result: DeathResult): Component? =
        catalog.templates(result.causeId, result.hasKiller)
                .randomOrNull()
                ?.let { render(it, result) }

    private fun render(template: String, result: DeathResult): Component {
        val victim = result.victim.displayName()
        val killer = result.killer?.displayName() ?: Component.empty()
        var rendered = Component.empty()
        var cursor = 0
        while (cursor < template.length) {
            val next = template.indexOf('{', cursor)
            if (next < 0) {
                return rendered.append(
                    Component.text(template.substring(cursor), NamedTextColor.WHITE),
                )
            }

            if (next > cursor) {
                rendered = rendered.append(
                    Component.text(template.substring(cursor, next), NamedTextColor.WHITE),
                )
            }

            val end = template.indexOf('}', next)
            if (end < 0) {
                return rendered.append(
                    Component.text(template.substring(next), NamedTextColor.WHITE),
                )
            }

            val component = when (val token = template.substring(next + 1, end)) {
                "label" -> labelComponent(catalog.label(result.label))
                "death" -> labelComponent(catalog.namedLabel("death", "死亡"))
                "suicide" -> labelComponent(catalog.namedLabel("suicide", "自杀"))
                "friendly_fire" -> labelComponent(catalog.namedLabel("friendly_fire", "误杀"))
                "victim" -> victim
                "killer" -> killer
                else -> Component.text("{$token}", NamedTextColor.WHITE)
            }

            rendered = rendered.append(component)
            cursor = end + 1
        }
        return rendered
    }

    private fun labelComponent(label: BuiltinDeathMessageCatalog.LabelEntry): Component =
        Component.text("${label.text} ➷ ", color(label.color))

    private fun color(raw: String) =
        NamedTextColor.NAMES.value(raw.lowercase()) ?: NamedTextColor.GRAY

}
