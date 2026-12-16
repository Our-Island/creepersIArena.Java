package top.ourisland.creepersiarena.core.game.mutation

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.ability.IAbilityGate
import top.ourisland.creepersiarena.api.config.StrictConfig
import top.ourisland.creepersiarena.api.game.mutation.IMutationEffect
import top.ourisland.creepersiarena.api.game.mutation.IMutationRegistry
import top.ourisland.creepersiarena.api.game.mutation.MutationId
import top.ourisland.creepersiarena.api.identity.RegistrationOwner
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.identity.OwnedRegistry

class MutationRegistry(
    private val logger: Logger,
    private val abilities: IAbilityGate,
    namespaces: NamespaceRegistry,
) : IMutationRegistry {

    private val effects = OwnedRegistry<MutationId, IMutationEffect>(namespaces)

    override fun registerMutation(owner: RegistrationOwner, effect: IMutationEffect) {
        require(!effect.type().isNone) {
            "core:none is reserved and cannot be registered as a mutation effect"
        }
        effects.register(owner, effect.type(), effect)
        reloadEffect(effect, mutationSection())
        logger.info(
            "[Mutation] Registered effect {} by {}.",
            effect.type(),
            owner.extensionId(),
        )
    }

    private fun reloadEffect(
        effect: IMutationEffect,
        mutationSettings: ConfigurationSection?,
    ) {
        var effectSection: ConfigurationSection? = null
        if (mutationSettings != null) {
            val effectsSection = StrictConfig.section(
                mutationSettings,
                "effects",
                "game.abilities.core.mutation.settings.effects",
            )
            if (effectsSection != null) {
                effectSection = StrictConfig.section(
                    effectsSection,
                    effect.configKey(),
                    "game.abilities.core.mutation.settings.effects." + effect.configKey(),
                )
            }
        }
        effect.reload(effectSection, logger)
    }

    private fun mutationSection(): ConfigurationSection? =
        abilities.config(CoreAbilities.MUTATION).settingsSection()

    fun clearOwner(owner: RegistrationOwner) {
        effects.clearOwner(owner)
    }

    fun reloadAll(mutationSection: ConfigurationSection?) =
        effects.values().forEach { reloadEffect(it, mutationSection) }

    fun get(type: MutationId?): IMutationEffect? =
        if (type == null) null else effects[type]?.value

    fun effects(): Collection<IMutationEffect> =
        effects.values()

    fun size(): Int =
        effects.entries().size

    fun clearPlayer(player: Player?) {
        if (player == null) return
        effects.values().forEach {
            try {
                it.clearPlayer(player)
            } catch (throwable: Throwable) {
                logger.warn(
                    "[Mutation] Failed to clear player for {}: {}",
                    it.type(),
                    throwable.message,
                    throwable,
                )
            }
        }
    }

}
