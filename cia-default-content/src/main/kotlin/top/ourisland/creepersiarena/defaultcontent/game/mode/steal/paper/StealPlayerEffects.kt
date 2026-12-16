package top.ourisland.creepersiarena.defaultcontent.game.mode.steal.paper

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.Component.text
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.NamedTextColor.DARK_AQUA
import net.kyori.adventure.text.format.NamedTextColor.GRAY
import net.kyori.adventure.text.format.TextDecoration.BOLD
import net.kyori.adventure.title.Title
import org.bukkit.*
import org.bukkit.entity.Firework
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import top.ourisland.creepersiarena.defaultcontent.game.mode.steal.rules.StealTeam
import kotlin.random.Random

internal fun Player.sound(
    sound: Sound,
    volume: Float = 1f,
    pitch: Float = 1f
) =
    playSound(
        this,
        sound,
        SoundCategory.PLAYERS,
        volume,
        pitch
    )

internal fun Player.effect(
    type: PotionEffectType,
    ticks: Int,
    amplifier: Int
) =
    addPotionEffect(
        PotionEffect(
            type,
            ticks,
            amplifier,
            true,
            false,
            false
        )
    )

internal fun Player.observe() {
    inventory.clear()
    gameMode = GameMode.SPECTATOR
    showTitle(
        Title.title(
            text("观察地图", GRAY),
            text("偷窃对抗", DARK_AQUA)
        )
    )
    sound(Sound.BLOCK_NOTE_BLOCK_BELL)
}

internal fun Player.prepare(seconds: Int) {
    inventory.clear()
    activePotionEffects.forEach { removePotionEffect(it.type) }
    effect(PotionEffectType.RESISTANCE, (seconds + 2) * 20, 5)
    effect(PotionEffectType.INSTANT_HEALTH, 20, 10)
    gameMode = GameMode.ADVENTURE
    sound(Sound.ENTITY_ENDER_EYE_DEATH)
}

internal fun Player.startRound() {
    gameMode = GameMode.ADVENTURE
    playSound(
        location,
        "minecraft:item.goat_horn.sound.0",
        SoundCategory.PLAYERS,
        1f,
        0.9f
    )
}

internal fun Player.protect() {
    gameMode = GameMode.ADVENTURE
    effect(PotionEffectType.RESISTANCE, 240, 5)
}

internal fun Player.victory(winner: StealTeam) {
    val title = text(
        "${winner.displayNameZh}获得了胜利！",
        winner.color
    ).decorate(BOLD)
    gameMode = GameMode.ADVENTURE
    showTitle(Title.title(title, Component.empty()))
    sound(Sound.ENTITY_ENDER_DRAGON_DEATH, 0.7f)
}

internal fun Player.finishMatch() {
    inventory.clear()
    effect(PotionEffectType.WEAKNESS, 60, 255)
    effect(PotionEffectType.INSTANT_HEALTH, 20, 14)
}

internal fun Player.firework() {
    fun color() = Color.fromRGB(Random.nextInt(0x1000000))
    val point = location.add(0.0, 1.5, 0.0)
    val rocket = world.spawn(point, Firework::class.java) {
        it.fireworkMeta = it.fireworkMeta.apply {
            power = 1
            addEffect(
                FireworkEffect.builder().with(FireworkEffect.Type.CREEPER)
                        .withColor(color(), color()).withFade(color())
                        .flicker(true).trail(true).build()
            )
        }
    }
    rocket.ticksToDetonate = 10
}

internal val StealTeam.color: NamedTextColor
    get() = if (this == StealTeam.RED) NamedTextColor.RED else NamedTextColor.BLUE

internal val StealTeam.displayNameZh: String
    get() = if (this == StealTeam.RED) "红队" else "蓝队"
