package top.ourisland.creepersiarena.defaultcontent.game.mode.battle;

import org.bukkit.configuration.ConfigurationSection;
import top.ourisland.creepersiarena.api.config.StrictConfig;

final class BattleRespawnConfig {

    private static final String RECOVERY_PATH = "game.abilities.cia.battle_respawn_recovery.settings";
    private static final String VISUALS_PATH = "game.abilities.cia.battle_respawn_visuals.settings";

    private BattleRespawnConfig() {
    }

    private static ConfigurationSection sub(
            ConfigurationSection section,
            String key,
            String path
    ) {
        return StrictConfig.section(section, key, path);
    }

    private static double positive(
            ConfigurationSection section,
            String key,
            double fallback,
            String path
    ) {
        var value = StrictConfig.decimal(section, key, fallback, path);
        if (!(value > 0.0D)) {
            throw new IllegalArgumentException("Invalid value at " + path + ": expected > 0");
        }
        return value;
    }

    private static int nonNegative(
            ConfigurationSection section,
            String key,
            int fallback,
            String path
    ) {
        var value = StrictConfig.integer(section, key, fallback, path);
        if (value < 0) {
            throw new IllegalArgumentException("Invalid value at " + path + ": expected >= 0");
        }
        return value;
    }

    record RecoveryConfig(
            double startHealth,
            double fullHealth,
            double healthStepPerSecond,
            int resistanceDurationTicks,
            int resistanceAmplifier,
            int healAmplifier
    ) {

        static RecoveryConfig fromSection(ConfigurationSection section) {
            var startHealth = positive(
                    section,
                    "start-health",
                    4.0D,
                    RECOVERY_PATH + ".start-health"
            );
            var fullHealth = positive(
                    section,
                    "full-health",
                    20.0D,
                    RECOVERY_PATH + ".full-health"
            );
            if (fullHealth < startHealth) {
                throw new IllegalArgumentException("Invalid value at " + RECOVERY_PATH
                        + ".full-health: expected >= start-health");
            }
            var resistance = sub(section, "resistance", RECOVERY_PATH + ".resistance");
            var instantHealth = sub(section, "instant-health", RECOVERY_PATH + ".instant-health");
            var healAmplifier = StrictConfig.integer(
                    instantHealth,
                    "amplifier",
                    0,
                    RECOVERY_PATH + ".instant-health.amplifier"
            );
            if (healAmplifier < -1) {
                throw new IllegalArgumentException("Invalid value at " + RECOVERY_PATH
                        + ".instant-health.amplifier: expected >= -1");
            }
            return new RecoveryConfig(
                    startHealth,
                    fullHealth,
                    positive(
                            section,
                            "health-step-per-second",
                            2.0D,
                            RECOVERY_PATH + ".health-step-per-second"
                    ),
                    nonNegative(
                            resistance,
                            "duration-ticks",
                            40,
                            RECOVERY_PATH + ".resistance.duration-ticks"
                    ),
                    nonNegative(
                            resistance,
                            "amplifier",
                            5,
                            RECOVERY_PATH + ".resistance.amplifier"
                    ),
                    healAmplifier
            );
        }

    }

    record VisualConfig(
            SoundConfig startSound,
            SoundConfig ambientSound,
            SoundConfig stepSound
    ) {

        static VisualConfig fromSection(ConfigurationSection section) {
            return new VisualConfig(
                    SoundConfig.fromSection(
                            sub(section, "start-sound", VISUALS_PATH + ".start-sound"),
                            VISUALS_PATH + ".start-sound",
                            "minecraft:entity.wither.spawn",
                            1.0F,
                            1.5F
                    ),
                    SoundConfig.fromSection(
                            sub(section, "ambient-sound", VISUALS_PATH + ".ambient-sound"),
                            VISUALS_PATH + ".ambient-sound",
                            "minecraft:block.beacon.ambient",
                            10.0F,
                            0.1F
                    ),
                    SoundConfig.fromSection(
                            sub(section, "step-sound", VISUALS_PATH + ".step-sound"),
                            VISUALS_PATH + ".step-sound",
                            "minecraft:item.lead.tied",
                            1.0F,
                            0.0F
                    )
            );
        }

    }

    record SoundConfig(
            String sound,
            float volume,
            float pitch
    ) {

        static SoundConfig fromSection(
                ConfigurationSection section,
                String path,
                String fallbackSound,
                float fallbackVolume,
                float fallbackPitch
        ) {
            var sound = StrictConfig.string(section, "sound", fallbackSound, path + ".sound");
            if (sound.isBlank() || !sound.matches("[a-z0-9._-]+:[a-z0-9_./-]+")) {
                throw new IllegalArgumentException(
                        "Invalid value at " + path + ".sound: expected namespaced sound id");
            }
            var volume = StrictConfig.decimal(
                    section,
                    "volume",
                    fallbackVolume,
                    path + ".volume"
            );
            if (volume < 0.0D) {
                throw new IllegalArgumentException(
                        "Invalid value at " + path + ".volume: expected >= 0");
            }
            var pitch = StrictConfig.decimal(section, "pitch", fallbackPitch, path + ".pitch");
            if (pitch < 0.0D || pitch > 2.0D) {
                throw new IllegalArgumentException(
                        "Invalid value at " + path + ".pitch: expected 0..2");
            }
            return new SoundConfig(sound, (float) volume, (float) pitch);
        }

    }

}
