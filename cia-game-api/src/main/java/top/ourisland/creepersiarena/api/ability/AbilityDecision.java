package top.ourisland.creepersiarena.api.ability;

/**
 * Ternary decision used by ability policies. DENY always has precedence over ALLOW.
 */
public enum AbilityDecision {

    PASS,
    ALLOW,
    DENY;

    public AbilityDecision combine(AbilityDecision other) {
        return switch (new Object()) {
            case Object _ when this == DENY || other == DENY -> DENY;
            case Object _ when this == ALLOW || other == ALLOW -> ALLOW;
            default -> PASS;
        };
    }

}
