package top.ourisland.creepersiarena.api.ability

fun interface IAbilityPolicy {

    fun evaluate(
        abilityId: AbilityId,
        context: AbilityContext?
    ): AbilityDecision

}
