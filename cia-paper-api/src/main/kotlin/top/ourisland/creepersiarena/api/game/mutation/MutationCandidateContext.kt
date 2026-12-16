package top.ourisland.creepersiarena.api.game.mutation

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.game.api.ArenaId
import top.ourisland.creepersiarena.game.api.Creation
import top.ourisland.creepersiarena.game.api.GameModeId

@ConsistentCopyVisibility
data class MutationCandidateContext private constructor(
    val game: Creation?,
    val modeId: GameModeId?,
    val arenaId: ArenaId?,
    val idleTicks: Int,
    val activeTargets: List<Player>
) {

    companion object {

        @JvmStatic
        @JvmName("create")
        operator fun invoke(
            game: Creation?,
            modeId: GameModeId?,
            arenaId: ArenaId?,
            idleTicks: Int,
            activeTargets: Collection<Player>?
        ): MutationCandidateContext =
            MutationCandidateContext(
                game,
                modeId,
                arenaId,
                idleTicks,
                java.util.List.copyOf(activeTargets.orEmpty())
            )

    }

}
