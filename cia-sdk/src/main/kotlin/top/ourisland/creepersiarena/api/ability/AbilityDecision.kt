package top.ourisland.creepersiarena.api.ability

enum class AbilityDecision {

    PASS,
    ALLOW,
    DENY;

    fun combine(other: AbilityDecision?): AbilityDecision = when {
        this == DENY || other == DENY -> DENY
        this == ALLOW || other == ALLOW -> ALLOW
        else -> PASS
    }

}
