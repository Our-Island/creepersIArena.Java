package top.ourisland.creepersiarena.core.game.mutation

import org.bukkit.configuration.ConfigurationSection
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.IAbilityConfigView
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.game.mutation.MutationClockMode

data class MutationConfig(
    val idleAttemptTicks: Int,
    val failedRollCounterValue: Int,
    val deathNudgeTicks: Int,
    val requireOnlineTarget: Boolean,
    val clockMode: MutationClockMode,
    val maxLogicalStepsPerRun: Int,
    val selection: MutationSelectionConfig,
) {

    init {
        require(idleAttemptTicks > 0) {
            "$ROOT.idle-attempt-ticks must be positive"
        }
        require(failedRollCounterValue in 0 until idleAttemptTicks) {
            "$ROOT.failed-roll-counter-value must be between 0 and ${idleAttemptTicks - 1}"
        }
        require(deathNudgeTicks >= 0) {
            "$ROOT.death-nudge-ticks must be >= 0"
        }
        require(maxLogicalStepsPerRun > 0) {
            "$ROOT.max-logical-steps-per-run must be positive"
        }
    }

    companion object {

        private const val ROOT = "game.abilities.core.mutation.settings"

        fun load(view: IAbilityConfigView?, logger: Logger): MutationConfig {
            val section = view?.settingsSection()
            return if (section == null) defaults() else fromSection(section)
        }

        fun defaults(): MutationConfig =
            MutationConfig(
                6000,
                500,
                1,
                true,
                MutationClockMode.AUTO,
                8,
                MutationSelectionConfig.defaults(),
            )

        fun fromSection(section: ConfigurationSection): MutationConfig {
            val root = ROOT
            val idleAttemptTicks = StrictConfig.integer(
                section,
                "idle-attempt-ticks",
                6000,
                "$root.idle-attempt-ticks",
            )
            val failedValue = StrictConfig.integer(
                section,
                "failed-roll-counter-value",
                500,
                "$root.failed-roll-counter-value",
            )
            return MutationConfig(
                idleAttemptTicks,
                failedValue,
                StrictConfig.integer(
                    section,
                    "death-nudge-ticks",
                    1,
                    "$root.death-nudge-ticks",
                ),
                StrictConfig.bool(
                    section,
                    "require-online-target",
                    true,
                    "$root.require-online-target",
                ),
                MutationClockMode.fromConfig(
                    StrictConfig.string(
                        section,
                        "clock-mode",
                        "AUTO",
                        "$root.clock-mode"
                    ),
                ),
                StrictConfig.integer(
                    section,
                    "max-logical-steps-per-run",
                    8,
                    "$root.max-logical-steps-per-run",
                ),
                selection(
                    StrictConfig.section(
                        section,
                        "selection",
                        "$root.selection"
                    ),
                    "$root.selection",
                ),
            )
        }

        private fun selection(
            section: ConfigurationSection?,
            root: String
        ): MutationSelectionConfig =
            if (section == null)
                MutationSelectionConfig.defaults()
            else
                MutationSelectionConfig(
                    StrictConfig.integer(
                        section,
                        "online-roll-min",
                        -5,
                        "$root.online-roll-min",
                    ),
                    StrictConfig.integer(
                        section,
                        "online-roll-max",
                        10,
                        "$root.online-roll-max",
                    ),
                    StrictConfig.integer(
                        section,
                        "offline-roll-min",
                        -5,
                        "$root.offline-roll-min",
                    ),
                    StrictConfig.integer(
                        section,
                        "offline-roll-max",
                        0,
                        "$root.offline-roll-max",
                    ),
                    StrictConfig.integer(
                        section,
                        "start-min-inclusive",
                        1,
                        "$root.start-min-inclusive",
                    ),
                )

    }

}
