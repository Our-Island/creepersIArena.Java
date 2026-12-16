package top.ourisland.creepersiarena.core.command.message

import java.util.*

class CommandPanel(title: String?, rows: List<String>?) {

    val title = title?.takeIf { it.isNotBlank() } ?: "CreepersIArena"
    val rows: List<String> = Collections.unmodifiableList(rows.orEmpty().toList())

    class Builder internal constructor(private val title: String?) {

        private val rows = mutableListOf<String>()

        fun rows(rows: List<String>?) =
            apply {
                rows?.forEach(::row)
            }

        fun row(row: String?) =
            apply {
                rows += row.orEmpty()
            }

        fun build() =
            CommandPanel(title, rows)

    }

    companion object {

        fun builder(title: String?) =
            Builder(title)

    }

}
