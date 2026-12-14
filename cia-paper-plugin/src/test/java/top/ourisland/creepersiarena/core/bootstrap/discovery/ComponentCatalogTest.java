package top.ourisland.creepersiarena.core.bootstrap.discovery;

import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import top.ourisland.creepersiarena.api.annotation.CiaJobDef;
import top.ourisland.creepersiarena.api.annotation.CiaSkillDef;
import top.ourisland.creepersiarena.api.game.team.TeamId;
import top.ourisland.creepersiarena.api.job.IJob;
import top.ourisland.creepersiarena.api.job.JobId;
import top.ourisland.creepersiarena.api.skill.*;
import top.ourisland.creepersiarena.api.skill.event.ITrigger;
import top.ourisland.creepersiarena.core.identity.NamespaceRegistry;
import top.ourisland.creepersiarena.core.identity.RegistrationOwnerAuthority;
import top.ourisland.creepersiarena.extension.api.ExtensionId;
import top.ourisland.creepersiarena.game.api.Namespace;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ComponentCatalogTest {

    @Test
    void tracksOwnersForRegisteredJobsAndSkills() {
        var namespaces = new NamespaceRegistry();
        var owner = RegistrationOwnerAuthority.issue(
                new ExtensionId("ext-one"),
                new Namespace("test")
        );
        namespaces.claim(owner);
        var catalog = new ComponentCatalog(namespaces);
        var job = new TestJob();
        var skill = new TestSkill();

        catalog.registerJob(owner, job);
        catalog.registerSkill(owner, skill);

        assertEquals(List.of(job), catalog.jobs());
        assertEquals(List.of(skill), catalog.skills());
        assertEquals(owner, catalog.ownerOfJob(JobId.parse("test:job")));
        assertEquals(owner, catalog.ownerOfSkill(SkillId.parse("test:job/primary")));
    }

    @Test
    void validatesSkillNamespacePathAndJobOwnershipAtRuntime() {
        var namespaces = new NamespaceRegistry();
        var alpha = RegistrationOwnerAuthority.issue(
                new ExtensionId("alpha-extension"),
                new Namespace("alpha")
        );
        var beta = RegistrationOwnerAuthority.issue(
                new ExtensionId("beta-extension"),
                new Namespace("beta")
        );
        namespaces.claim(alpha);
        namespaces.claim(beta);
        var catalog = new ComponentCatalog(namespaces);
        catalog.registerJob(alpha, manualJob("alpha:job"));
        catalog.registerJob(beta, manualJob("beta:job"));

        assertThrows(
                IllegalArgumentException.class, () -> catalog.registerSkill(
                        alpha,
                        new ManualSkill("alpha:job/foreign", "beta:job")
                )
        );
        assertThrows(
                IllegalArgumentException.class, () -> catalog.registerSkill(
                        alpha,
                        new ManualSkill("alpha:unrelated/skill", "alpha:job")
                )
        );
    }

    private static IJob manualJob(String id) {
        return new IJob() {
            @Override
            public JobId id() {
                return JobId.parse(id);
            }

            @Override
            public ItemStack display() {
                return null;
            }

            @Override
            public ItemStack[] armorTemplate(TeamId team) {
                return new ItemStack[4];
            }
        };
    }

    @CiaJobDef(id = "test:job")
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

    @CiaSkillDef(
            id = "test:job/primary",
            job = "test:job",
            type = SkillType.ACTIVE,
            slot = 0
    )
    private static final class TestSkill implements ISkillDefinition {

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


    private record ManualSkill(
            SkillId id,
            JobId jobId
    ) implements ISkillDefinition {

        private ManualSkill(String id, String jobId) {
            this(SkillId.parse(id), JobId.parse(jobId));
        }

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
