package top.ourisland.creepersiarena.core.job.skill

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.ability.CoreAbilities
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.event.impl.TickEvent
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime
import top.ourisland.creepersiarena.core.job.skill.ui.SkillHotbarRenderer
import top.ourisland.creepersiarena.core.player.SessionRoster
import top.ourisland.creepersiarena.game.api.PlayerState
import top.ourisland.creepersiarena.game.runtime.ScaledTickAccumulator
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult
import java.util.concurrent.atomic.AtomicLong

class SkillTickTask(
    private val players: SessionRoster,
    private val registry: SkillRegistry,
    private val runtime: SkillRuntime,
    private val plugin: Plugin,
    private val renderer: SkillHotbarRenderer,
    private val tickScale: (() -> Double)?,
    private val maxSteps: (() -> Int)?,
) {

    private data class Skills(
        val job: JobId,
        val cooldown: Boolean,
        val hotbar: Boolean
    )

    private val log = LoggerFactory.getLogger(javaClass)
    private val tasks = PaperTasks.of(plugin)
    private val clock = ScaledTickAccumulator()
    private val tick = AtomicLong()

    val nowTick
        get() = tick.get()

    fun tick() {
        val steps = clock.steps(
            tickScale?.invoke() ?: 1.0,
            maxSteps?.invoke() ?: 1
        )
        if (steps <= 0) return
        val first = nowTick + 1
        val local = mutableMapOf<Player, Skills>()
        Bukkit.getOnlinePlayers().forEach { player ->
            if (Bukkit.isOwnedByCurrentRegion(player)) {
                players.lookup(player)?.skills()?.let { local[player] = it }
            } else {
                schedule(player, first, steps)
            }
        }
        repeat(steps) {
            val now = tick.incrementAndGet()
            local.forEach { (player, skills) -> execute(player, skills, now) }
        }
        local.forEach { (player, skills) -> render(player, skills, nowTick) }
    }

    private fun schedule(
        player: Player,
        first: Long,
        steps: Int
    ) {
        val entry = players.lookup(player) ?: return
        val token = entry.member.participation ?: return
        if (entry.member.state != PlayerState.IN_GAME) return
        val id = player.uniqueId
        val task = tasks.later(player, { current, _ ->
            val latest = players.lookup(current) ?: return@later
            if (latest.session !== entry.session || latest.member.participation != token ||
                latest.roster.phase() != entry.roster.phase()
            ) return@later
            val skills = latest.skills() ?: return@later
            repeat(steps) { execute(current, skills, first + it) }
            render(current, skills, first + steps - 1)
        }, null, 1)
        task.completion().whenComplete { result, failure ->
            if (failure != null || result == TaskResult.REJECTED)
                log.error("Skill tick failed for {} at {}", id, first, failure)
        }
    }

    private fun SessionRoster.Entry.skills(): Skills? {
        if (member.state != PlayerState.IN_GAME || member.participation == null)
            return null
        if (!roster.allowSkillTicks(member) || !roster.enabled(member, CoreAbilities.SKILL_RUNTIME))
            return null
        return Skills(
            member.job ?: return null,
            roster.enabled(member, CoreAbilities.SKILL_COOLDOWN),
            roster.enabled(member, CoreAbilities.SKILL_HOTBAR),
        )
    }

    private fun execute(
        player: Player,
        skills: Skills,
        now: Long
    ) {
        val context = SkillContext(
            player,
            plugin,
            TickEvent(now),
            null,
            null,
            now,
            runtime.skillConfig,
        )
        runtime.handle(
            skills.job,
            context,
            skills.cooldown
        )
    }

    private fun render(
        player: Player,
        skills: Skills,
        now: Long
    ) {
        if (skills.hotbar)
            renderer.render(
                player,
                registry.skillsOf(skills.job),
                now
            )
    }

}
