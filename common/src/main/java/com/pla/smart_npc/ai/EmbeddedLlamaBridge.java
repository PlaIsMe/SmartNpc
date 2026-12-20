package com.pla.smart_npc.ai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.FileSystemException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

/** JNI library shipped in the mod jar, extracted only because System.load needs a real file. */
final class EmbeddedLlamaBridge {
    static final String VERSION = "embedded llama.cpp";
    private record Platform(String directory, String suffix) {
        String filename() { return "smartnpc_llama" + suffix; }
        String resource() { return "/META-INF/natives/smartnpc/" + directory + "/" + filename(); }
    }
    private static boolean loaded;

    private EmbeddedLlamaBridge() {}

    static void requirePlatform() {
        Platform platform = platform();
        if (EmbeddedLlamaBridge.class.getResource(platform.resource()) == null) {
            throw new IllegalArgumentException("This mod build is missing the bundled llama.cpp library for " + platform.directory());
        }
    }

    private static Platform platform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        if (List.of("amd64", "x86_64").contains(arch)) {
            if (os.startsWith("windows")) return new Platform("windows-x64", ".dll");
            if (os.equals("linux")) return new Platform("linux-x64", ".so");
        }
        throw new IllegalArgumentException("Bundled AI requires Windows or Linux (glibc) x64 with AVX2/FMA/F16C/BMI2. Use Legacy chat or configure an external runtime.");
    }

    static synchronized void load(Path directory) throws IOException {
        if (loaded) return;
        Platform platform = platform();
        Path base = directory.toAbsolutePath().normalize().resolve("native").resolve(platform.directory());
        // Refuse redirected native storage; never load a library supplied by a custom model catalog.
        for (Path ancestor = base; ancestor != null; ancestor = ancestor.getParent()) {
            if (Files.isSymbolicLink(ancestor)) throw new IOException("Native runtime storage cannot use symbolic links");
        }
        Files.createDirectories(base);
        Path library = base.resolve(platform.filename());
        Path temporary = Files.createTempFile(base, "smartnpc_llama-", platform.suffix());
        try {
            try (var input = EmbeddedLlamaBridge.class.getResourceAsStream(platform.resource())) {
                if (input == null) throw new IOException("Missing bundled llama.cpp library " + platform.resource());
                Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
            }
            // Compare directly with the jar's bytes; no separate checksum or runtime manifest.
            if (!Files.isRegularFile(library, LinkOption.NOFOLLOW_LINKS) || Files.mismatch(library, temporary) != -1) {
                try {
                    Files.move(temporary, library, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (FileSystemException locked) {
                    // Another Minecraft instance may still have the old DLL mapped on Windows.
                    library = temporary;
                    library.toFile().deleteOnExit();
                    temporary = null;
                }
            }
        } finally { if (temporary != null) Files.deleteIfExists(temporary); }
        try { System.load(library.toAbsolutePath().toString()); }
        catch (UnsatisfiedLinkError error) { throw new IOException("Cannot load bundled llama.cpp native library: " + error.getMessage(), error); }
        loaded = true;
    }

    // Actor-owned handles never escape the provider. UTF-8 byte arrays preserve emoji/CJK;
    // JNI's modified-UTF-8 String API would corrupt non-BMP characters.
    static native long open(byte[] path, int contextSize, int threads, int timeoutSeconds, Thread owner) throws Exception;
    static native byte[] generate(long handle, byte[] system, byte[] user, byte[] schema, int maxTokens, double temperature, int timeoutSeconds, Thread owner) throws Exception;
    static native void close(long handle);
}
