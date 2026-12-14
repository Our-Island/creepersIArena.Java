package top.ourisland.creepersiarena.defaultcontent.game.death

import org.bukkit.Bukkit
import org.bukkit.SoundCategory
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority.MONITOR
import org.bukkit.event.Listener
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType.REGENERATION
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.game.death.ArenaPlayerDeathResolvedEvent
import top.ourisland.creepersiarena.defaultcontent.DefaultContentAbilities.KILL_FEEDBACK
import top.ourisland.creepersiarena.game.api.player.ActiveRoster
import top.ourisland.creepersiarena.paper.api.PaperTasks
import top.ourisland.creepersiarena.paper.api.TaskResult

internal class BuiltinKillFeedbackService(
    private val players: ActiveRoster,
    private val tasks: PaperTasks,
) : Listener {

    @EventHandler(priority = MONITOR)
    fun onDeathResolved(event: ArenaPlayerDeathResolvedEvent) {
        val result = event.result()
        if (!result.hasKiller() || result.selfKill()) return
        val killer = result.killer() ?: return
        val roster = players.current() ?: return
        val id = killer.uniqueId
        val member = roster.member(id) ?: return
        val token = member.participation ?: return
        if (!roster.enabled(member, KILL_FEEDBACK)) return
        val streak = result.killerStreakAfterKill()
        if (Bukkit.isOwnedByCurrentRegion(killer)) {
            if (killer.isOnline) killer.reward(streak)
            return
        }
        val task = tasks.later(killer, { owner, _ ->
            val current = players.current() ?: return@later
            if (current.session() == roster.session() && current.member(id)?.participation == token)
                owner.reward(streak)
        }, null, 1)
        task.completion().whenComplete { status, error ->
            if (status == TaskResult.REJECTED || error != null)
                LoggerFactory.getLogger(javaClass).error("Kill feedback failed for {}", id, error)
        }
    }

    private fun Player.reward(streak: Int) {
        addPotionEffect(
            PotionEffect(
                REGENERATION,
                60,
                2,
                true,
                true,
                true
            )
        )
        for ((minStreak, sound, volume, pitch) in STREAK_SOUNDS) {
            if (streak < minStreak)
                break
            play(sound, volume, pitch)
        }
    }

    private data class SoundCue(
        val minStreak: Int,
        val sound: String,
        val volume: Float,
        val pitch: Float
    )

    private companion object {

        val STREAK_SOUNDS = listOf(
            SoundCue(0, "entity.player.attack.strong", 80f, 0f),
            SoundCue(0, "block.anvil.land", 1f, 1f),
            SoundCue(2, "entity.warden.sonic_boom", 1f, 2f),
            SoundCue(3, "entity.player.breath", 1f, 0f),
            SoundCue(4, "entity.ender_dragon.growl", 1f, 1.5f),
            SoundCue(6, "entity.wither.ambient", 1f, 0.2f),
            SoundCue(7, "entity.wither.death", 1f, 0f),
            SoundCue(9, "ui.toast.challenge_complete", 1f, 1f)
        )

    }

    private fun Player.play(
        sound: String,
        volume: Float,
        pitch: Float
    ) =
        playSound(
            location,
            "minecraft:$sound",
            SoundCategory.PLAYERS,
            volume,
            pitch
        )

}
