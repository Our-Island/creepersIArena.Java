package top.ourisland.creepersiarena.defaultcontent.economy.cosmetic.particle

import net.kyori.adventure.text.Component
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.economy.cosmetic.*
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities

internal class ConfiguredParticleCosmetic(
    private val id: CosmeticId,
    private val displayName: Component,
    private val icon: ItemStack,
    private val schedule: ParticleSchedule,
    emissions: List<ParticleEmission>,
    private val abilities: IAbilityGate,
) : IParticleCosmetic {

    private val emissions = emissions.toList()

    override fun id(): CosmeticId =
        id

    override fun slot(): CosmeticSlot =
        CosmeticSlot.PARTICLE_TRAIL

    override fun displayName(): Component =
        displayName

    override fun icon(): ItemStack =
        icon.clone()

    override fun schedule(): ParticleSchedule =
        schedule

    override fun spawn(context: ParticleCosmeticContext) {
        val enabled = when (context.player) {
            null -> abilities.isEnabledForGame(
                DefaultContentAbilities.PARTICLE_COSMETICS,
                "particle_cosmetic",
            )
            else -> abilities.isEnabled(
                DefaultContentAbilities.PARTICLE_COSMETICS,
                context.player,
                "particle_cosmetic",
            )
        }
        if (!enabled)
            return
        emissions.forEach { it.spawn(context) }
    }

}
