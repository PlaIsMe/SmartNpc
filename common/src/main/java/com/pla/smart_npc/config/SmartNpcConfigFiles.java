package com.pla.smart_npc.config;

import com.pla.smart_npc.SmartNpc;
import dev.architectury.platform.Platform;

import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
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

    public static Path localSkinsDirectory() {
        return directory().resolve("local_skins");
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
        migrateLocalSkins();
    }

    private static void migrateLocalSkins() {
        Path legacy = directory().resolve("local-skins");
        Path target = localSkinsDirectory();
        try {
            Files.createDirectories(target);
            if (!Files.isDirectory(legacy, LinkOption.NOFOLLOW_LINKS)) return;
            try (var files = Files.newDirectoryStream(legacy)) {
                for (Path source : files) {
                    Path filename = source.getFileName();
                    Path destination = target.resolve(filename);
                    if (!LocalNpcSkin.isValidFilename(filename.toString()) || !Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)
                            || Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
                        continue;
                    }
                    try {
                        Files.move(source, destination);
                    } catch (IOException failure) {
                        SmartNpc.LOGGER.warn("Could not migrate local skin {}", source, failure);
                    }
                }
            }
        } catch (IOException | DirectoryIteratorException failure) {
            SmartNpc.LOGGER.warn("Could not prepare the Smart NPC local skins folder {}", target, failure);
        }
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
