package com.pla.smart_npc.client.renderer;

import com.mojang.blaze3d.platform.NativeImage;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.config.LocalNpcSkin;
import com.pla.smart_npc.config.SmartNpcConfigFiles;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** File reads and decoding run on the IO pool. The cache and texture manager belong to the render thread. */
public final class LocalSkinTextures {
    private static final int MAX_BYTES = 256 * 1024;
    private static final int MAX_CACHED = 128;
    private static final long RECHECK_MILLIS = 3000L;
    private static final Map<String, Entry> SKINS = new LinkedHashMap<>(16, 0.75F, true);
    private static int pending;

    private LocalSkinTextures() {}

    @Nullable
    public static ResourceLocation texture(@Nullable LocalNpcSkin skin) {
        if (skin == null) return null;
        return get(skin.filename()).texture;
    }

    public static boolean isLoading(LocalNpcSkin skin) {
        return !get(skin.filename()).checked;
    }

    private static Entry get(String filename) {
        Entry entry = SKINS.computeIfAbsent(filename, key -> new Entry());
        long now = Util.getMillis();
        if (!entry.loading && pending < 4 && now >= entry.nextCheck) {
            entry.loading = true;
            entry.nextCheck = now + RECHECK_MILLIS;
            pending++;
            Path file = SmartNpcConfigFiles.localSkinsDirectory().resolve(filename);
            FileStamp previous = entry.stamp;
            Minecraft client = Minecraft.getInstance();
            CompletableFuture.supplyAsync(() -> read(file, previous), Util.ioPool())
                    .whenCompleteAsync((result, failure) -> finish(client, filename, entry, result, failure), client);
        }
        if (SKINS.size() > MAX_CACHED) {
            var iterator = SKINS.entrySet().iterator();
            while (iterator.hasNext()) {
                Entry candidate = iterator.next().getValue();
                if (candidate != entry && !candidate.loading) {
                    release(candidate);
                    iterator.remove();
                    break;
                }
            }
        }
        return entry;
    }

    private static ReadResult read(Path file, @Nullable FileStamp previous) {
        FileStamp stamp = null;
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            if (!attributes.isRegularFile() || attributes.size() > MAX_BYTES) {
                return new ReadResult(null, null, false);
            }
            stamp = new FileStamp(attributes.lastModifiedTime(), attributes.size(), attributes.fileKey());
            if (stamp.equals(previous)) return new ReadResult(stamp, null, true);
            byte[] bytes;
            try (var stream = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                bytes = stream.readNBytes(MAX_BYTES + 1);
            }
            // Check the PNG signature and IHDR dimensions before allocating a native image.
            ByteBuffer header = ByteBuffer.wrap(bytes);
            if (bytes.length < 33 || bytes.length > MAX_BYTES || header.getLong() != 0x89504E470D0A1A0AL
                    || header.getInt() != 13 || header.getInt() != 0x49484452 || header.getInt() != 64 || header.getInt() != 64) {
                return new ReadResult(stamp, null, false);
            }
            return new ReadResult(stamp, NativeImage.read(bytes), false);
        } catch (IOException | RuntimeException failure) {
            return new ReadResult(stamp, null, false);
        }
    }

    private static void finish(Minecraft client, String filename, Entry entry, ReadResult result, Throwable failure) {
        pending--;
        entry.loading = false;
        entry.checked = true;
        if (failure == null && result.unchanged()) return;
        release(entry);
        entry.stamp = failure == null ? result.stamp() : null;
        if (failure == null && result.image() != null) {
            DynamicTexture texture = null;
            try {
                texture = new DynamicTexture(result.image());
                entry.texture = client.getTextureManager().register("smartnpc_local_skin", texture);
            } catch (RuntimeException error) {
                if (texture == null) result.image().close();
                else texture.close();
                SmartNpc.LOGGER.warn("Could not upload Smart NPC skin {}", filename, error);
            }
        }
    }

    private static void release(Entry entry) {
        if (entry.texture != null) {
            Minecraft.getInstance().getTextureManager().release(entry.texture);
            entry.texture = null;
        }
    }

    private record FileStamp(FileTime modified, long size, Object key) {}
    private record ReadResult(FileStamp stamp, NativeImage image, boolean unchanged) {}

    private static final class Entry {
        FileStamp stamp;
        ResourceLocation texture;
        long nextCheck;
        boolean loading;
        boolean checked;
    }
}
