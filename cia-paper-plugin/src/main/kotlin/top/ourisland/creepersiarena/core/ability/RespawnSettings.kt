package top.ourisland.creepersiarena.core.ability

import top.ourisland.creepersiarena.api.ability.IAbilityConfigView
import top.ourisland.creepersiarena.game.api.player.DisabledRespawn

private const val FALLBACK = "abilities.core.respawn_countdown.settings.disabled-fallback"

fun IAbilityConfigView.disabledRespawn(): DisabledRespawn {
    val default = DisabledRespawn.IMMEDIATE_RESPAWN
    val raw = getString("settings.disabled-fallback", default.name)
    require(raw.isNotBlank()) { "$FALLBACK must not be blank" }
    val name = raw.trim().uppercase()
    return DisabledRespawn.entries.find { it.name == name }
        ?: throw IllegalArgumentException("Invalid value at $FALLBACK: $raw")
}
