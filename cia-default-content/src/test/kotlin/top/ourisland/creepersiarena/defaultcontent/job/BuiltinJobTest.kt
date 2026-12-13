package top.ourisland.creepersiarena.defaultcontent.job

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BuiltinJobTest {

    @Test
    fun baseEquipmentLeavesEachGameplaySkillInItsOriginalSlot() {
        val kits = listOf(
            AvengerJob() to listOf(1, 8),
            BloodlineJob() to listOf(1, 2, 3),
            CreeperJob() to listOf(0, 1, 2),
            GolemJob() to listOf(1, 2),
            MoisonJob() to listOf(0, 1, 2, 8),
            WolongJob() to listOf(0, 1, 2, 8),
            YsahanJob() to listOf(1, 2, 8),
        )
        val armor = mapOf(
            "avenger" to listOf("chainmail_chestplate", "sculk_sensor"),
            "bloodline" to listOf("netherite_boots", "leather_helmet"),
            "creeper" to listOf("leather_chestplate", "redstone"),
            "golem" to listOf("netherite_leggings", "netherite_chestplate"),
            "moison" to listOf("netherite_chestplate", "feather"),
            "wolong" to listOf("leather_chestplate", "leather_helmet"),
            "ysahan" to listOf("leather_chestplate", "cod"),
        )
        kits.forEach { (job, slots) ->
            val definition = job.definition
            val name = definition.id.path
            assertEquals(slots, definition.skills.map { it.slot }, name)
            val gear = definition.equipment.associateBy { it.slot }
            assertEquals(definition.equipment.size, gear.size)
            assertEquals(emptySet<Int>(), slots.intersect(gear.keys), name)
            assertEquals(
                armor.getValue(name),
                (36..39).mapNotNull { gear[it]?.key?.removePrefix("minecraft:") },
                name,
            )
        }
    }

}
