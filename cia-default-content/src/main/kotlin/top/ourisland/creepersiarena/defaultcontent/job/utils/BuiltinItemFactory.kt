package top.ourisland.creepersiarena.defaultcontent.job.utils

import net.kyori.adventure.text.Component
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ArmorMeta
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.LeatherArmorMeta
import org.bukkit.inventory.meta.trim.ArmorTrim
import org.bukkit.inventory.meta.trim.TrimMaterial
import org.bukkit.inventory.meta.trim.TrimPattern
import top.ourisland.creepersiarena.api.game.team.TeamId

internal data class ModifierSpec(
    val attribute: Attribute,
    val amount: Double,
    val operation: AttributeModifier.Operation,
    val slot: EquipmentSlot,
    val name: String,
)

internal fun weapon(
    material: Material,
    name: String,
    lore: List<String>,
    damage: Double,
    speed: Double,
    enchants: Map<Enchantment, Int> = emptyMap(),
): ItemStack =
    skillItem(material, name, lore).apply {
        val meta = itemMeta
        meta.isUnbreakable = true
        meta.addModifier(
            ModifierSpec(
                Attribute.ATTACK_DAMAGE,
                damage,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND,
                "weapon_damage"
            )
        )
        meta.addModifier(
            ModifierSpec(
                Attribute.ATTACK_SPEED,
                speed,
                AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlot.HAND,
                "weapon_speed"
            )
        )
        meta.enchant(enchants)
        meta.hideFlags()
        itemMeta = meta
    }

internal fun skillItem(
    material: Material,
    name: String,
    lore: List<String>
): ItemStack =
    ItemStack(material).apply {
        val meta = itemMeta
        meta.displayName(Component.text(name))
        meta.lore(lore.map(Component::text))
        meta.hideFlags()
        itemMeta = meta
    }

private fun ItemMeta.addModifier(spec: ModifierSpec) {
    val key = builtinKey(spec.name.trim().ifEmpty { "modifier" })
    addAttributeModifier(
        spec.attribute,
        AttributeModifier(
            key,
            spec.amount,
            spec.operation,
            spec.slot.group
        )
    )
}

private fun ItemMeta.enchant(enchants: Map<Enchantment, Int>) {
    for ((enchantment, level) in enchants)
        addEnchant(enchantment, level, true)
}

internal fun ItemMeta.hideFlags() {
    addItemFlags(*ItemFlag.entries.toTypedArray())
}

internal fun armor(
    material: Material,
    name: String,
    lore: List<String>,
    trimMaterial: TrimMaterial? = null,
    trimPattern: TrimPattern? = null,
    leatherColor: Int? = null,
    modifiers: List<ModifierSpec> = emptyList(),
    enchants: Map<Enchantment, Int> = emptyMap(),
): ItemStack = ItemStack(material).apply {
    val meta = itemMeta
    meta.displayName(Component.text(name))
    meta.lore(lore.map(Component::text))
    meta.isUnbreakable = true
    if (meta is ArmorMeta && trimMaterial != null && trimPattern != null) {
        meta.trim = ArmorTrim(trimMaterial, trimPattern)
    }
    @Suppress("UsePropertyAccessSyntax")
    if (meta is LeatherArmorMeta && leatherColor != null)
        meta.setColor(Color.fromRGB(leatherColor))
    modifiers.forEach(meta::addModifier)
    meta.enchant(enchants)
    meta.hideFlags()
    itemMeta = meta
}

internal fun trimMaterialForTeam(team: TeamId?): TrimMaterial =
    when (team.equipmentIndex) {
        1 -> TrimMaterial.REDSTONE
        2 -> TrimMaterial.LAPIS
        3 -> TrimMaterial.GOLD
        4 -> TrimMaterial.EMERALD
        else -> TrimMaterial.QUARTZ
    }

internal fun teamLeatherColor(
    team: TeamId?,
    red: Int,
    blue: Int,
    third: Int,
    fourth: Int
): Int =
    when (team.equipmentIndex) {
        2 -> blue
        3 -> third
        4 -> fourth
        else -> red
    }

private val TeamId?.equipmentIndex: Int
    get() = this?.number ?: if (this?.value == "blue") 2 else 1
