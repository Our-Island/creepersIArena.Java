package top.ourisland.creepersiarena.api.game.mutation

import org.bukkit.World
import org.bukkit.entity.Player
import org.slf4j.Logger
import top.ourisland.creepersiarena.game.api.Creation

interface IMutationEffectContext {

    fun logger(): Logger

    fun world(): World? =
        null

    fun game(): Creation? =
        null

    fun clockMode(): MutationClockMode

    fun targets(scope: MutationTargetScope): Collection<Player>

}
