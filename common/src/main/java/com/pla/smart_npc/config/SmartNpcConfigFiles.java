package com.pla.smart_npc.config;

import com.pla.smart_npc.SmartNpc;
import dev.architectury.platform.Platform;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SmartNpcConfigFiles {
    public static final String COMMON = fileName("common.toml");
    public static final String NAMES = fileName("names.toml");
    public static final String COMPATIBILITY = fileName("compatibility.toml");
    public static final String CLIENT = fileName("client.toml");
    static final String LEGACY_EPIC_FIGHT = fileName("epicfight.toml");

    private SmartNpcConfigFiles() {
    }

    private static String fileName(String name) {
        return SmartNpc.MODID + File.separator + name;
    }

    public static Path directory() {
        return Platform.getConfigFolder().resolve(SmartNpc.MODID);
    }

    public static void migrate() {
        try {
            Files.createDirectories(directory());
        } catch (IOException failure) {
            SmartNpc.LOGGER.warn("Could not create Smart NPC config directory {}", directory(), failure);
            return;
        }
        moveIfAbsent(COMMON, "smart_npc-server.toml", "smart_npc-common.toml");
        moveIfAbsent(NAMES, "smart_npc-names.toml");
        moveIfAbsent(COMPATIBILITY, "smart_npc-compat.toml");
        moveIfAbsent(CLIENT, "smart_npc-client.toml");
        moveIfAbsent(LEGACY_EPIC_FIGHT, "smart_npc-epicfight.toml");
        SmartNpcCompatConfig.migrateLegacyEpicFightConfig();
    }

    private static void moveIfAbsent(String name, String... legacyNames) {
        Path root = Platform.getConfigFolder();
        Path target = root.resolve(name);
        for (String legacyName : legacyNames) {
            Path source = root.resolve(legacyName);
            if (Files.exists(target) || !Files.isRegularFile(source)) {
                continue;
            }
            try {
                Files.move(source, target);
                SmartNpc.LOGGER.info("Moved Smart NPC config {} to {}", source, target);
                return;
            } catch (IOException failure) {
                SmartNpc.LOGGER.warn("Could not move Smart NPC config {} to {}", source, target, failure);
                return;
            }
        }
    }
}
