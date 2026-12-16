package top.ourisland.creepersiarena.api.ability

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.identity.ContextAttributeKey
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.GameModeId

@ConsistentCopyVisibility
data class AbilityContext private constructor(
    val player: Player?,
    val modeId: GameModeId?,
    val arenaId: ArenaId?,
    val phase: String?,
    val reason: String?,
    val attributes: Map<ContextAttributeKey<*>, Any>
) {

    fun <T> attribute(key: ContextAttributeKey<T>): T? {
        val value = attributes[key] ?: return null
        check(key.type.isInstance(value)) {
            "Ability context attribute ${key.asString()} contains ${value.javaClass.name}, expected ${key.type.name}"
        }
        return key.type.cast(value)
    }

    class Builder {

        private val attributes = linkedMapOf<ContextAttributeKey<*>, Any>()
        private var player: Player? = null
        private var modeId: GameModeId? = null
        private var arenaId: ArenaId? = null
        private var phase: String? = null
        private var reason: String? = null

        fun player(player: Player?): Builder =
            apply { this.player = player }

        fun modeId(modeId: GameModeId?): Builder =
            apply { this.modeId = modeId }

        fun arenaId(arenaId: ArenaId?): Builder =
            apply { this.arenaId = arenaId }

        fun phase(phase: String?): Builder =
            apply { this.phase = phase }

        fun reason(reason: String?): Builder =
            apply { this.reason = reason }

        fun <T> attribute(key: ContextAttributeKey<T>, value: T?): Builder =
            apply {
                if (value == null) {
                    attributes.remove(key)
                } else {
                    require(key.type.isInstance(value)) {
                        "Value for ${key.asString()} must be ${key.type.name}"
                    }
                    attributes[key] = value
                }
            }

        fun attributes(values: Map<ContextAttributeKey<*>, Any>?): Builder =
            apply {
                attributes.putAll(values.orEmpty())
            }

        fun build(): AbilityContext =
            invoke(
                player,
                modeId,
                arenaId,
                phase,
                reason,
                attributes
            )

    }

    companion object {

        @JvmStatic
        fun builder(): Builder =
            Builder()

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            player: Player?,
            modeId: GameModeId?,
            arenaId: ArenaId?,
            phase: String?,
            reason: String?,
            attributes: Map<ContextAttributeKey<*>, Any>?
        ): AbilityContext =
            AbilityContext(
                player,
                modeId,
                arenaId,
                phase,
                reason,
                java.util.Map.copyOf(attributes.orEmpty())
            )

    }

}
