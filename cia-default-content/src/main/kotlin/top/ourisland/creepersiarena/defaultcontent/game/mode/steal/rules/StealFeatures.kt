package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules

import top.ourisland.creepersiarena.api.ability.AbilityId
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CELEBRATION_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CELEBRATION_FIREWORKS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_CHOOSE_JOB_PHASE
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_ROUND_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SELECTION_BARRIERS
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_SPECTATOR_TOUR
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.STEAL_WAITING_BOSSBAR
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.config.StealModeConfig

internal fun StealState.features(
    config: StealModeConfig,
    waiting: Waiting?,
    enabled: (AbilityId, StealPhase, String) -> Boolean,
) =
    buildSet {
        fun gate(
            feature: Feature,
            id: AbilityId,
            phase: StealPhase = stage.phase,
            reason: String = id.path(),
        ) {
            if (enabled(id, phase, reason)) add(feature)
        }

        gate(
            Feature.SYNC_BARRIERS, STEAL_SELECTION_BARRIERS,
            reason = "steal_selection_barriers_sync"
        )

        val locking = stage is Stage.Countdown
                && stage.remaining == 1
                && waiting != null
                && waiting.ready >= config.requiredReadyPlayers(waiting.population)
        if (waiting != null)
            gate(Feature.WAITING_BAR, STEAL_WAITING_BOSSBAR)
        if (locking || stage is Stage.Tour)
            gate(Feature.TOUR, STEAL_SPECTATOR_TOUR, StealPhase.SPECTATOR_TOUR)

        val choosing = when (stage) {
            is Stage.Tour -> stage.remaining == 1 && players.teams.isNotEmpty()
            is Stage.Intermission -> stage.remaining == 1 && players.absent() == null
            else -> locking && Feature.TOUR !in this && waiting.requests.isNotEmpty()
        }

        if (choosing)
            gate(Feature.BARRIERS, STEAL_SELECTION_BARRIERS, StealPhase.CHOOSE_JOB)
        if (choosing || stage is Stage.Selection)
            gate(Feature.SELECTION, STEAL_CHOOSE_JOB_PHASE, StealPhase.CHOOSE_JOB)
        if (stage is Stage.Playing)
            gate(Feature.ROUND_BAR, STEAL_ROUND_BOSSBAR)
        if (stage is Stage.Intermission || stage is Stage.Final) {
            gate(Feature.CELEBRATION_BAR, STEAL_CELEBRATION_BOSSBAR)
            gate(Feature.FIREWORKS, STEAL_CELEBRATION_FIREWORKS)
        }
    }
