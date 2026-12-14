package top.ourisland.creepersiarena.api.metadata;

import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef;
import top.ourisland.creepersiarena.api.game.team.TeamId;
import top.ourisland.creepersiarena.api.job.IJob;
import top.ourisland.creepersiarena.api.skill.ISkillDefinition;
import top.ourisland.creepersiarena.api.skill.ISkillExecutor;
import top.ourisland.creepersiarena.api.skill.ISkillIcon;
import top.ourisland.creepersiarena.api.skill.SkillType;
import top.ourisland.creepersiarena.api.skill.event.ITrigger;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MetadataAnnotationTest {

    @Test
    void readsJobAndSkillAnnotations() {
        var job = JobMetadata.of(TestJob.class);
        var skill = SkillMetadata.of(TestSkill.class);

        assertEquals("custom:job", job.id().asString());
        assertFalse(job.enabledByDefault());
        assertEquals("custom:job/primary", skill.id().asString());
        assertEquals("custom:job", skill.job().asString());
        assertEquals(SkillType.ACTIVE, skill.type());
        assertEquals(3, skill.slot());
        assertEquals(12, skill.defaultCooldown());
    }

    @Test
    void missingAnnotationsFailFast() {
        assertThrows(IllegalStateException.class, () -> JobMetadata.of(UnannotatedJob.class));
        assertThrows(IllegalStateException.class, () -> SkillMetadata.of(UnannotatedSkill.class));
    }

    @CiaJobDef(
            id = "custom:job",
            enabledByDefault = false
    )
    private static final class TestJob implements IJob {

        @Override
        public ItemStack display() {
            return null;
        }

        @Override
        public ItemStack[] armorTemplate(TeamId team) {
            return new ItemStack[4];
        }

    }

    private static final class UnannotatedJob extends TestJobBase {

    }

    private abstract static class TestJobBase implements IJob {

        @Override
        public ItemStack display() {
            return null;
        }

        @Override
        public ItemStack[] armorTemplate(TeamId team) {
            return new ItemStack[4];
        }

    }


    @CiaSkillDef(
            id = "custom:job/primary",
            job = "custom:job",
            type = SkillType.ACTIVE,
            slot = 3,
            defaultCooldown = 12
    )
    private static final class TestSkill extends TestSkillBase {

    }

    private static final class UnannotatedSkill extends TestSkillBase {

    }

    private abstract static class TestSkillBase implements ISkillDefinition {

        @Override
        public List<ITrigger> triggers() {
            return List.of();
        }

        @Override
        public ISkillIcon icon() {
            return _ -> null;
        }

        @Override
        public ISkillExecutor executor() {
            return (_, _) -> {
            };
        }

    }

}
