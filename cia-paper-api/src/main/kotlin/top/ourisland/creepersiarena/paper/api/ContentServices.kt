package top.ourisland.creepersiarena.paper.api

import org.bukkit.entity.Player
import top.ourisland.creepersiarena.api.economy.store.StoreId
import top.ourisland.creepersiarena.api.economy.store.StoreItemId
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.api.job.IJob
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.game.api.player.LobbySelection
import java.util.*

fun interface JobLookup {

    fun getJob(id: JobId): IJob?

}

fun interface JobSkills {

    fun skillsOf(job: JobId): List<ISkillDefinition>

}

fun interface SkillHotbar {

    fun render(
        player: Player,
        skills: List<@JvmSuppressWildcards ISkillDefinition>,
        tick: Long
    )

}

fun interface SkillTicks {

    fun nowTick(): Long

}

fun interface AttributionTicks {

    fun currentTick(): Long

}

fun interface ParticleSettings {

    fun viewerRadius(radius: Double)

}

fun interface PurchaseRecorder {

    fun recordPurchaseAsync(
        player: UUID,
        store: StoreId,
        item: StoreItemId,
        transaction: String?,
        result: String
    )

}

interface LobbyKits {

    fun applyHubKit(
        player: Player,
        selection: LobbySelection,
        teams: List<TeamId>,
        showJobs: Boolean
    )

    fun applyJobSelectionKit(
        player: Player,
        selection: LobbySelection
    )

}
