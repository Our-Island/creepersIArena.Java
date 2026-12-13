package top.ourisland.creepersiarena.core.job.skill

import org.bukkit.Material
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.slf4j.LoggerFactory
import top.ourisland.creepersiarena.api.game.player.PlayerSessionStore
import top.ourisland.creepersiarena.api.job.JobId
import top.ourisland.creepersiarena.api.skill.*
import top.ourisland.creepersiarena.api.skill.event.ITrigger
import top.ourisland.creepersiarena.api.skill.event.SkillContext
import top.ourisland.creepersiarena.api.skill.event.impl.TickEvent
import top.ourisland.creepersiarena.api.skill.runtime.SkillActivationRejectedException
import top.ourisland.creepersiarena.api.testsupport.TestBukkit.player
import top.ourisland.creepersiarena.core.ability.AbilityContextFactory
import top.ourisland.creepersiarena.core.ability.AbilityGate
import top.ourisland.creepersiarena.core.ability.AbilityService
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry
import top.ourisland.creepersiarena.core.job.skill.runtime.InMemorySkillStateStore
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRegistry
import top.ourisland.creepersiarena.core.job.skill.runtime.SkillRuntime
import top.ourisland.creepersiarena.core.job.skill.ui.CooldownIcon
import java.nio.file.Path
import java.util.*
import kotlin.io.path.writeText

class SkillRuntimeTest {

    @Test
    fun cooldownUsesTicksOnlyDuringTheFinalSecond() {
        assertNull(CooldownIcon.forTicks(0))
        assertEquals(CooldownIcon(Material.BIRCH_BUTTON, 20), CooldownIcon.forTicks(20))
        assertEquals(CooldownIcon(Material.STONE_BUTTON, 2), CooldownIcon.forTicks(21))
        assertEquals(CooldownIcon(Material.STONE_BUTTON, 64), CooldownIcon.forTicks(2000))
    }

    @Test
    fun rejectedActivationsDoNotConsumeCooldownOrSkipLaterSkills(@TempDir dir: Path) {
        val file = dir.resolve("config.yml")
        file.writeText(
            /* language=YAML */ """
            game:
              abilities:
                core:
                  skill_runtime:
                    enabled: true
                    default-active: true
            """.trimIndent()
        )
        val logger = LoggerFactory.getLogger(javaClass)
        val namespaces = NamespaceRegistry()
        val gate = AbilityGate(
            AbilityService(logger, file, { null }, namespaces),
            AbilityContextFactory(logger) { null },
        )
        val sessions = PlayerSessionStore()
        val player = player(UUID.randomUUID())
        val job = JobId.parse("core:job")
        sessions.getOrCreate(player).selectedJob(job)
        val owner = namespaces.coreOwner()
        val registry = SkillRegistry(sessions, namespaces) { owner }
        val store = InMemorySkillStateStore()
        var factor = 0.5
        val runtime = SkillRuntime(
            registry,
            store,
            { factor },
            { true },
            { null },
            { gate }
        )
        val calls = mutableListOf<Int>()

        fun skill(slot: Int) = object : ISkillDefinition {
            override fun jobId() =
                job

            override fun id() =
                SkillId.parse("core:job/skill$slot")

            override fun type() =
                if (slot == 0) SkillType.ACTIVE else SkillType.PASSIVE

            override fun uiSlot() =
                slot

            override fun cooldownSeconds() =
                3

            override fun icon() =
                ISkillIcon { error("Unexpected icon request") }

            override fun triggers() =
                listOf(ITrigger { error("Broken trigger") }, ITrigger { true })

            override fun executor() =
                ISkillExecutor { _, _ ->
                    calls += slot
                    if (slot == 1) throw SkillActivationRejectedException.reject()
                }
        }

        val active = skill(0)
        registry.registerAll(owner, listOf(skill(2), skill(1), active))
        fun fire(tick: Long, source: SkillId?) {
            runtime.handle(
                SkillContext(
                    player,
                    null,
                    TickEvent(tick),
                    null,
                    source,
                    tick,
                    runtime.skillConfig()
                )
            )
        }
        fire(1, null)
        fire(2, active.id())
        fire(40, active.id())
        assertEquals(listOf(1, 2, 0, 1, 1), calls)
        assertEquals(42L, store.cooldownEndsAtTick(player.uniqueId, active.id()))
        factor = 0.0
        fire(41, active.id())
        assertEquals(listOf(0, 1, 2), calls.takeLast(3))
        assertEquals(42L, store.cooldownEndsAtTick(player.uniqueId, active.id()))
    }

}
