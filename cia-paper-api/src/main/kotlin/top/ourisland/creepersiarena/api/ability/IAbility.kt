package top.ourisland.creepersiarena.api.ability

@Suppress("INAPPLICABLE_JVM_NAME")
interface IAbility {

    @get:JvmName("id")
    val id: AbilityId

    fun reload(view: IAbilityConfigView?) =
        Unit

}
