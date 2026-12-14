package top.ourisland.creepersiarena.api.ability

interface IAbilityAdmin {

    fun setAdminEnabled(abilityId: AbilityId, enabled: Boolean)

    fun adminEnabled(abilityId: AbilityId): Boolean

    fun abilityIds(): List<AbilityId>

    fun config(abilityId: AbilityId): IAbilityConfigView

    fun isEnabled(id: AbilityId?, context: AbilityContext?): Boolean

    fun reload()

}
