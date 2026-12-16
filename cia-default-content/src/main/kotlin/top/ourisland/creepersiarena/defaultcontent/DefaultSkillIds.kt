package top.ourisland.creepersiarena.defaultcontent

import top.ourisland.creepersiarena.api.skill.SkillId

internal object DefaultSkillIds {

    val AVENGER_BLOOD_BLINK = skill("avenger/blood_blink")
    val AVENGER_REVENGE_GRASP = skill("avenger/revenge_grasp")

    val BLOODLINE_BLOOD_ORB = skill("bloodline/blood_orb")
    val BLOODLINE_LEAP = skill("bloodline/leap")
    val BLOODLINE_SPRINT = skill("bloodline/sprint")

    val CREEPER_CREEPER = skill("creeper/creeper")
    val CREEPER_CROSSBOW = skill("creeper/crossbow")
    val CREEPER_FIREWORKS = skill("creeper/fireworks")

    val GOLEM_STONEFORM = skill("golem/stoneform")
    val GOLEM_RIFT_FANGS = skill("golem/rift_fangs")

    val MOISON_BLOWGUN = skill("moison/blowgun")
    val MOISON_VOLLEY = skill("moison/volley")
    val MOISON_SHADOWSTEP = skill("moison/shadowstep")
    val MOISON_SPECTRAL_RESERVE = skill("moison/spectral_reserve")

    val WOLONG_FAN_DASH = skill("wolong/fan_dash")
    val WOLONG_SKY_LANTERN = skill("wolong/sky_lantern")
    val WOLONG_REPEATING_CROSSBOW = skill("wolong/repeating_crossbow")
    val WOLONG_EMPTY_FORT = skill("wolong/empty_fort")

    val YSAHAN_PUMPKIN_TRICK = skill("ysahan/pumpkin_trick")
    val YSAHAN_WHALE = skill("ysahan/whale")
    val YSAHAN_IT_WAS_ME = skill("ysahan/it_was_me")

    private fun skill(path: String): SkillId =
        SkillId.of(DefaultContentIds.key(path))

}
