package top.ourisland.creepersiarena.defaultcontent.game.mutation.acceleratedtime

import org.bukkit.configuration.ConfigurationSection
import org.jetbrains.annotations.Unmodifiable
import top.ourisland.creepersiarena.api.config.StrictConfig

internal class AcceleratedTimeMessageSet(startMessages: List<String>, endMessages: List<String>) {

    init {
        require(startMessages.isNotEmpty()) { "accelerated-time.messages.start-messages must not be empty" }
        require(endMessages.isNotEmpty()) { "accelerated-time.messages.end-messages must not be empty" }
    }

    val startMessages: @Unmodifiable List<String> = java.util.List.copyOf(startMessages)
    val endMessages: @Unmodifiable List<String> = java.util.List.copyOf(endMessages)

    fun randomStart(): String =
        startMessages.random()

    fun randomEnd(): String =
        endMessages.random()

    companion object {

        fun fromSection(section: ConfigurationSection?): AcceleratedTimeMessageSet {
            if (section == null) return defaults()
            val defaults = defaults()
            return AcceleratedTimeMessageSet(
                StrictConfig.stringList(
                    section,
                    "start-messages",
                    defaults.startMessages,
                    "game.mutations.cia.accelerated_time.start-messages",
                ),
                StrictConfig.stringList(
                    section,
                    "end-messages",
                    defaults.endMessages,
                    "game.mutations.cia.accelerated_time.end-messages",
                ),
            )
        }

        fun defaults(): AcceleratedTimeMessageSet =
            AcceleratedTimeMessageSet(defaultStartMessages(), defaultEndMessages())

        private fun defaultStartMessages(): List<String> =
            listOf(
                "🕸 神秘的力量开始操控魔法",
                "🕸 一股神秘的力量...",
                "🕸 时间要开始加速了？还好，只加速了一部分...吗？",
                "🕸 快快快！太慢了太慢了！",
            )

        private fun defaultEndMessages(): List<String> =
            listOf(
                "🕸 神秘的力量消失了...",
                "🕸 时间流速恢复正常...",
                "🕸 你感觉身体变慢了...",
                "🕸 好像世界变慢了？",
            )

    }

}
