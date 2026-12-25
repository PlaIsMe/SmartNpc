package com.pla.smart_npc.ai;

import com.pla.smart_npc.SmartNpc;
import dev.architectury.platform.Platform;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Instance-local weights and download staging stay outside the pack's configuration. */
public final class AiModelStorage {
    public static final String FOLDER = "smart_npc_models";

    private AiModelStorage() {}

    public static Path directory() throws IOException {
        Path models = Platform.getGameFolder().resolve(FOLDER).toAbsolutePath().normalize();
        checkAncestors(models);
        Files.createDirectories(models);
        return models;
    }

    private static void checkAncestors(Path base) throws IOException {
        for (Path path = base; path != null; path = path.getParent()) {
            if (Files.isSymbolicLink(path)) throw new IOException("AI model directory must not contain symlinks");
        }
    }

    static Path file(String file) throws IOException {
        AiModelManifest.validateFileName(file);
        Path models = directory();
        Path target = models.resolve(file).normalize();
        if (!target.getParent().equals(models) || Files.isSymbolicLink(target)) throw new IOException("Unsafe AI model destination");
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Model target is not a regular file");
        return target;
    }

    static boolean missing(AiConfig config, AiModelManifest catalog) throws IOException {
        if (!config.enabled || config.externalRuntime || config.fakeProvider) return false;
        for (var model : catalog.models()) {
            if (model.id().equals(config.modelId) && model.file().equals(config.modelFile)) {
                Path path = file(model.file());
                return !Files.isRegularFile(path) || Files.size(path) != model.downloadBytes() || updateAvailable(path, model);
            }
        }
        return true;
    }

    // Settings poll once per second. Cache display checks only. Replacement and deletion
    // always read the actual file again, even if its name, length and time are unchanged.
    private record Stamp(Object key, long size, FileTime modified) {
        static Stamp read(Path path) throws IOException {
            var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()) throw new IOException("Expected a regular model file");
            return new Stamp(attributes.fileKey(), attributes.size(), attributes.lastModifiedTime());
        }
    }
    private record Checked(Stamp stamp, String digest) {}
    private static final Map<Path, Checked> checkedModels = new ConcurrentHashMap<>();

    private static String digest(Path path, boolean cache) throws IOException {
        Stamp before = Stamp.read(path);
        Checked checked = checkedModels.get(path);
        if (cache && checked != null && checked.stamp().equals(before)) return checked.digest();
        String hash = com.google.common.io.Files.asByteSource(path.toFile()).hash(com.google.common.hash.Hashing.sha256()).toString();
        if (!before.equals(Stamp.read(path))) throw new IOException("Model changed while verifying " + path);
        if (cache) checkedModels.put(path, new Checked(before, hash));
        return hash;
    }

    static boolean updateAvailable(Path path, AiModelManifest.Model model) throws IOException {
        return previousDownload(path, model, true);
    }

    static boolean previousDownload(Path path, AiModelManifest.Model model, boolean cache) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return false;
        for (var old : AiModelManifest.previous(model)) {
            if (old.file().equals(path.getFileName().toString()) && Files.size(path) == old.downloadBytes()
                    && old.sha256().equalsIgnoreCase(digest(path, cache))) return true;
        }
        return false;
    }

    private static boolean outdated(Path source, AiModelManifest catalog) throws IOException {
        for (var model : catalog.models()) {
            if (!model.file().equals(source.getFileName().toString()) || !AiModelManifest.isBuiltInRelease(model)) continue;
            if (Files.size(source) != model.downloadBytes()) return true;
            return !model.sha256().equalsIgnoreCase(digest(source, false));
        }
        return false;
    }

    // Runs on an I/O worker before startup and when opening settings outside a world.
    static synchronized void prepare(Path configDirectory) {
        try {
            AiModelManifest catalog = AiModelManifest.load(configDirectory);
            migrateLegacy(configDirectory, catalog);
            for (var model : catalog.models()) cleanup(configDirectory, catalog, model);
        } catch (IOException error) {
            SmartNpc.LOGGER.warn("Could not prepare Smart NPC model storage", error);
        }
    }

    private static void migrateLegacy(Path configDirectory, AiModelManifest catalog) {
        Path legacy = configDirectory.resolve("models").toAbsolutePath().normalize();
        if (!Files.isDirectory(legacy, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            checkAncestors(legacy);
            try (var entries = Files.newDirectoryStream(legacy, "*.gguf")) {
                for (Path source : entries) {
                    if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) continue;
                    try {
                        Path target = file(source.getFileName().toString());
                        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) || outdated(source, catalog)) {
                            Path previous = target.getParent().resolve("previous");
                            checkAncestors(previous);
                            Files.createDirectories(previous);
                            target = previous.resolve(source.getFileName());
                        }
                        Files.move(source, target);
                        SmartNpc.LOGGER.info("Moved Smart NPC model to {}", target);
                    } catch (IOException | IllegalArgumentException error) {
                        SmartNpc.LOGGER.warn("Kept original model at {}. Check this file before exporting a modpack: {}", source, error.getMessage());
                    }
                }
            }
            removeEmpty(legacy);
        } catch (IOException | java.nio.file.DirectoryIteratorException error) {
            SmartNpc.LOGGER.warn("Could not migrate Smart NPC models from {}", legacy, error);
        }
    }

    private static void removeEmpty(Path folder) throws IOException {
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) return;
        try {
            Files.delete(folder);
        } catch (java.nio.file.DirectoryNotEmptyException ignored) {
            // Unrelated files, custom models and other pending upgrades belong to the user.
        }
    }

    // Also runs on startup to finish interrupted upgrades. Only retire a known predecessor
    // of this exact model, language and style after its replacement has been verified.
    static synchronized void cleanup(Path configDirectory, AiModelManifest catalog, AiModelManifest.Model model) {
        var history = AiModelManifest.previous(model);
        if (history.isEmpty()) return;
        try {
            Path current = file(model.file());
            if (!Files.isRegularFile(current) || Files.size(current) != model.downloadBytes()) return;
            Path root = current.getParent();
            Path legacy = configDirectory.resolve("models").toAbsolutePath().normalize();
            Path previous = root.resolve("previous");
            boolean verified = false;
            for (var old : history) {
                if (catalog.models().stream().anyMatch(other -> !other.id().equals(model.id()) && other.file().equals(old.file()))) continue;
                for (Path folder : java.util.List.of(legacy, previous, root)) {
                    Path candidate = folder.resolve(old.file());
                    if (candidate.equals(current) || !Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) continue;
                    checkAncestors(folder);
                    if (!verified) {
                        if (!model.sha256().equalsIgnoreCase(digest(current, false))) return;
                        verified = true;
                    }
                    if (!previousDownload(candidate, model, false)) continue;
                    Files.delete(candidate);
                    SmartNpc.LOGGER.info("Removed superseded Smart NPC download {}", candidate);
                    if (!folder.equals(root)) removeEmpty(folder);
                }
            }
        } catch (IOException error) {
            SmartNpc.LOGGER.warn("Could not finish model cleanup for {}. Will retry on next load.", model.id(), error);
        }
    }
}
