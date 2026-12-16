package top.ourisland.creepersiarena.defaultcontent.game.death

import top.ourisland.creepersiarena.api.game.death.DeathCauseId
import top.ourisland.creepersiarena.defaultcontent.DefaultContentIds

internal object DefaultContentDeathCauses {

    val creeperFireworkCrossbow = skill("creeper", "firework_crossbow")

    private fun skill(jobPath: String, causePath: String): DeathCauseId =
        DeathCauseId.of(
            DefaultContentIds.NAMESPACE,
            "skill/$jobPath/$causePath",
        )

    val creeperFireworkMount = skill("creeper", "firework_mount")

    val moisonArrow1 = skill("moison", "arrow_1")

    val moisonArrow2 = skill("moison", "arrow_2")

    val avengerNormalHit = skill("avenger", "normal_hit")

    val avengerStrongHit = skill("avenger", "strong_hit")

    val bloodlineSkill1 = skill("bloodline", "skill_1")

    val bloodlineSkill2 = skill("bloodline", "skill_2")

    val golemSkill1 = skill("golem", "skill_1")

    val golemFangs = skill("golem", "fangs")

    val wolongFan = skill("wolong", "fan")

    val wolongArrow = skill("wolong", "arrow")

    val ysahanRod = skill("ysahan", "rod")

    val ysahanFishExplosion = skill("ysahan", "fish_explosion")

    fun isCreeperExplosion(causeId: DeathCauseId): Boolean =
        causeId == creeperExplosionEnemy || causeId == creeperExplosionFriendly || causeId == creeperExplosionSelf

    val creeperExplosionEnemy = skill("creeper", "explosion_enemy")

    val creeperExplosionFriendly = skill("creeper", "explosion_friendly")

    val creeperExplosionSelf = skill("creeper", "explosion_self")

}
