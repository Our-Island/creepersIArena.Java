package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.api.ability.AbilityId

internal object DefaultContentAbilities {

    val BATTLE_RESPAWN_RECOVERY = AbilityId.of(DefaultContentIds.key("battle_respawn_recovery"))
    val BATTLE_RESPAWN_VISUALS = AbilityId.of(DefaultContentIds.key("battle_respawn_visuals"))
    val BATTLE_BOSSBAR = AbilityId.of(DefaultContentIds.key("battle_bossbar"))
    val BATTLE_MAP_PROGRESS_ROTATION =
        AbilityId.of(DefaultContentIds.key("battle_map_progress_rotation"))
    val BATTLE_PROGRESS_FEEDBACK = AbilityId.of(DefaultContentIds.key("battle_progress_feedback"))
    val KILL_FEEDBACK = AbilityId.of(DefaultContentIds.key("kill_feedback"))
    val BUILTIN_DEATH_CLEANUP = AbilityId.of(DefaultContentIds.key("builtin_death_cleanup"))
    val STEAL_WAITING_BOSSBAR = AbilityId.of(DefaultContentIds.key("steal_waiting_bossbar"))
    val STEAL_SPECTATOR_TOUR = AbilityId.of(DefaultContentIds.key("steal_spectator_tour"))
    val STEAL_CHOOSE_JOB_PHASE = AbilityId.of(DefaultContentIds.key("steal_choose_job_phase"))
    val STEAL_ROUND_BOSSBAR = AbilityId.of(DefaultContentIds.key("steal_round_bossbar"))
    val STEAL_CELEBRATION_BOSSBAR = AbilityId.of(DefaultContentIds.key("steal_celebration_bossbar"))
    val STEAL_SELECTION_BARRIERS = AbilityId.of(DefaultContentIds.key("steal_selection_barriers"))
    val STEAL_OBJECTIVE_FEEDBACK = AbilityId.of(DefaultContentIds.key("steal_objective_feedback"))
    val STEAL_CELEBRATION_FIREWORKS =
        AbilityId.of(DefaultContentIds.key("steal_celebration_fireworks"))
    val PARTICLE_STORE = AbilityId.of(DefaultContentIds.key("particle_store"))
    val PARTICLE_COSMETICS = AbilityId.of(DefaultContentIds.key("particle_cosmetics"))
    val PARTICLE_PREVIEW_DISPLAYS = AbilityId.of(DefaultContentIds.key("particle_preview_displays"))

}
