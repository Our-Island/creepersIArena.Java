package top.ourisland.creepersiarena.core.job.skill.ui

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import top.ourisland.creepersiarena.api.skill.ISkillDefinition
import top.ourisland.creepersiarena.api.skill.runtime.ISkillStateStore
import top.ourisland.creepersiarena.core.config.LangKeyResolver
import top.ourisland.creepersiarena.core.config.Translations

internal data class CooldownIcon(
    val material: Material,
    val amount: Int
) {

    companion object {

        fun forTicks(ticks: Long): CooldownIcon? =
            when {
                ticks <= 0 -> null
                ticks <= 20 -> CooldownIcon(Material.BIRCH_BUTTON, ticks.toInt())
                else -> CooldownIcon(
                    Material.STONE_BUTTON,
                    ((ticks + 19) / 20).toInt().coerceIn(1, 64)
                )
            }

    }

}

class SkillHotbarRenderer(
    private val codec: SkillItemCodec,
    private val store: ISkillStateStore,
    private val translations: Translations,
) {

    fun render(player: Player?, skills: List<ISkillDefinition?>?, nowTick: Long) {
        if (player == null || skills == null) return
        val inventory = player.inventory
        val desired = arrayOfNulls<ISkillDefinition>(9)
        skills.forEach {
            val slot = it?.uiSlot() ?: return@forEach
            if (slot in desired.indices)
                desired[slot] = it
        }

        desired.forEachIndexed { slot, skill ->
            val current = inventory.getItem(slot)
            if (skill == null) {
                if (current != null && codec.isSkillItem(current))
                    inventory.setItem(slot, null)
                return@forEachIndexed
            }

            val next = buildItem(player, skill, nowTick)
            if (current == null
                || codec.readSkillId(current) != skill.id()
                || !current.isSimilar(next)
                || current.amount != next.amount
            ) {
                inventory.setItem(slot, next)
            }
        }
    }

    private fun buildItem(
        player: Player,
        skill: ISkillDefinition,
        now: Long
    ): ItemStack {
        val remaining = store.cooldownRemainingTicks(
            player.uniqueId,
            skill.id(),
            now
        )
        val cooldown = CooldownIcon.forTicks(remaining)
        val item =
            if (cooldown == null) {
                val icon = skill.icon().buildIcon(player)?.clone()
                    ?: ItemStack(Material.BARRIER)
                if (icon.amount <= 0)
                    icon.amount = 1
                icon
            } else {
                ItemStack(cooldown.material, cooldown.amount).apply {
                    val meta = itemMeta
                    if (meta != null) {
                        meta.displayName(Component.text("[冷却中] ${skill.label(player)}"))
                        itemMeta = meta
                    }
                }
            }
        codec.markSkill(item, skill.id(), skill.uiSlot())
        return item
    }

    private fun ISkillDefinition.label(player: Player): String {
        val key = LangKeyResolver.skillName(this)
        translations[key]?.let { return it }
        val name = icon().buildIcon(player)?.itemMeta?.displayName() ?: return id().asString()
        return PlainTextComponentSerializer.plainText().serialize(name)
    }

}
