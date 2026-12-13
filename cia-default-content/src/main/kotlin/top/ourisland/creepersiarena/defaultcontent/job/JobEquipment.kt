package top.ourisland.creepersiarena.defaultcontent.job

import org.bukkit.Material
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER
import org.bukkit.attribute.AttributeModifier.Operation.ADD_SCALAR
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.EquipmentSlot.*
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.trim.TrimMaterial
import org.bukkit.inventory.meta.trim.TrimPattern
import top.ourisland.creepersiarena.api.game.team.TeamId
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory.armor
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory.mod
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory.teamLeatherColor
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory.trimMaterialForTeam
import top.ourisland.creepersiarena.defaultcontent.job.utils.BuiltinItemFactory.weapon
import top.ourisland.creepersiarena.extension.api.ItemTemplate

private class Piece(
    slot: Int,
    material: String,
    val create: (Material, TeamId?) -> ItemStack,
) {

    val template = ItemTemplate("minecraft:$material", 1, slot)

}

enum class JobEquipment(private vararg val pieces: Piece) {

    AVENGER(
        Piece(0, "iron_sword") { _, _ -> AvengerJob.buildWeapon(false) },
        Piece(38, "chainmail_chestplate") { _, team -> AvengerJob.buildChest(team, false) },
        Piece(39, "sculk_sensor") { _, _ -> AvengerJob.buildHelmet(false) },
    ),

    BLOODLINE(
        Piece(0, "golden_hoe") { material, _ ->
            weapon(
                material,
                "血镰",
                listOf("✎ 伤害 4 / 攻速 1.8", "❃ 左键使用"),
                3.0,
                -2.2,
                emptyMap(),
            )
        },
        Piece(36, "netherite_boots") { material, team ->
            armor(
                material,
                "战靴",
                listOf("✎ 血嗣喜欢它的响声", "❈ 速度 + 5 %"),
                trimMaterialForTeam(team),
                TrimPattern.WARD,
                null,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        FEET,
                        "cia_bloodline_boots_armor"
                    ),
                    mod(
                        Attribute.MOVEMENT_SPEED,
                        0.05,
                        ADD_SCALAR,
                        FEET,
                        "cia_bloodline_boots_speed"
                    ),
                ),
                null,
            )
        },
        Piece(39, "leather_helmet") { material, team ->
            armor(
                material,
                "皮帽",
                listOf("✎ 藏着不愿告人的秘密"),
                trimMaterialForTeam(team),
                TrimPattern.WARD,
                5247232,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        HEAD,
                        "cia_bloodline_hat"
                    )
                ),
                null,
            )
        },
    ),

    CREEPER(
        Piece(38, "leather_chestplate") { material, team ->
            armor(
                material,
                "迷彩服",
                listOf("✎ 用来自欺欺人"),
                trimMaterialForTeam(team),
                TrimPattern.BOLT,
                13572,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        CHEST,
                        "cia_creeper_chest"
                    )
                ),
                null,
            )
        },
        Piece(39, "redstone") { material, _ ->
            armor(
                material,
                "红石粉",
                listOf("✎ 难道爆破者用他的头点燃苦力怕？", "❈ 爆炸保护 Ⅰ"),
                null,
                null,
                null,
                emptyList(),
                mapOf(Enchantment.BLAST_PROTECTION to 1),
            )
        },
    ),

    GOLEM(
        Piece(0, "diamond_axe") { material, _ ->
            weapon(
                material,
                "戈仑重斧",
                listOf("✎ 伤害 7 / 攻速 0.8", "❃ 左键使用"),
                6.0,
                -3.2,
                emptyMap(),
            )
        },
        Piece(37, "netherite_leggings") { material, team ->
            armor(
                material,
                "岩石护腿",
                listOf("✎ 它也是戈仑石人的一部分", "❈ 护甲 + 2"),
                trimMaterialForTeam(team),
                TrimPattern.EYE,
                null,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        2.0,
                        ADD_NUMBER,
                        LEGS,
                        "cia_golem_legs"
                    )
                ),
                null,
            )
        },
        Piece(38, "netherite_chestplate") { material, team ->
            armor(
                material,
                "岩石核心",
                listOf(
                    "✎ 戈仑石人没有心脏",
                    "❈ 血量 + 2",
                    "❈ 速度 - 10 %"
                ),
                trimMaterialForTeam(team),
                TrimPattern.EYE,
                null,
                listOf(
                    mod(
                        Attribute.MAX_HEALTH,
                        2.0,
                        ADD_NUMBER,
                        CHEST,
                        "cia_golem_health"
                    ),
                    mod(
                        Attribute.MOVEMENT_SPEED,
                        -0.10,
                        ADD_SCALAR,
                        CHEST,
                        "cia_golem_speed"
                    ),
                ),
                null,
            )
        },
    ),

    MOISON(
        Piece(38, "netherite_chestplate") { material, team ->
            armor(
                material,
                "重甲",
                listOf("✎ 至少真的很重"),
                trimMaterialForTeam(team),
                TrimPattern.DUNE,
                null,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        CHEST,
                        "cia_moison_chest_armor"
                    ),
                    mod(
                        Attribute.KNOCKBACK_RESISTANCE,
                        0.0,
                        ADD_NUMBER,
                        CHEST,
                        "cia_moison_chest_kb"
                    ),
                ),
                null,
            )
        },
        Piece(39, "feather") { material, _ ->
            armor(
                material,
                "羽毛",
                listOf("✎ 莫桑击落空中飞鸟的战利品"),
                null,
                null,
                null,
                emptyList(),
                null,
            )
        },
    ),

    WOLONG(
        Piece(
            38,
            "leather_chestplate"
        ) { material, team ->
            armor(
                material,
                "布衣",
                listOf("✎ 平平无奇"),
                trimMaterialForTeam(team),
                TrimPattern.SILENCE,
                0,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        CHEST,
                        "cia_wolong_chest"
                    )
                ),
                null,
            )
        },
        Piece(39, "leather_helmet") { material, team ->
            armor(
                material,
                "布帽",
                listOf("✎ 平平无奇"),
                trimMaterialForTeam(team),
                TrimPattern.SILENCE,
                16777215,
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        HEAD,
                        "cia_wolong_hat"
                    )
                ),
                null,
            )
        },
    ),

    YSAHAN(
        Piece(0, "fishing_rod") { material, _ ->
            weapon(
                material,
                "神奇鱼竿",
                listOf("❈ 附魔 击退 Ⅰ", "✎ 伤害 5 / 攻速 1.0", "❃ 左键使用"),
                4.0,
                -3.0,
                mapOf(Enchantment.KNOCKBACK to 1),
            )
        },
        Piece(38, "leather_chestplate") { material, team ->
            armor(
                material,
                "背带裤",
                listOf("✎ 故人之姿"),
                TrimMaterial.QUARTZ,
                TrimPattern.TIDE,
                teamLeatherColor(
                    team,
                    13435137,
                    21943,
                    13873152,
                    634368
                ),
                listOf(
                    mod(
                        Attribute.ARMOR,
                        0.0,
                        ADD_NUMBER,
                        CHEST,
                        "cia_ysahan_chest"
                    )
                ),
                null,
            )
        },
        Piece(39, "cod") { material, _ ->
            armor(
                material,
                "鱼",
                listOf("✎ I'm a WHALE"),
                null,
                null,
                null,
                emptyList(),
                null
            )
        },
    );

    internal val templates =
        pieces.map { it.template }

    internal fun build(item: ItemTemplate, team: TeamId?): ItemStack {
        val piece = pieces.single { it.template == item }
        val material = Material.valueOf(item.key.substringAfter(':').uppercase())
        return piece.create(material, team).apply { amount = item.amount }
    }

}
