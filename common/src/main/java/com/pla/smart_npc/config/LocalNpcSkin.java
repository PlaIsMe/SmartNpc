package com.pla.smart_npc.config;

import java.util.regex.Pattern;

/** A Minecraft skin filename and its arm geometry, as stored in the roster. */
public record LocalNpcSkin(String filename, boolean slim) {
    private static final Pattern PNG_FILENAME = Pattern.compile("(?i)[^\\p{Cntrl}<>:\"/\\\\|?*]{1,180}\\.png");

    public LocalNpcSkin {
        if (!isValidFilename(filename)) {
            throw new IllegalArgumentException("Expected a PNG filename in local_skins");
        }
    }

    public static boolean isValidFilename(String filename) {
        return !filename.isBlank() && filename.equals(filename.strip()) && PNG_FILENAME.matcher(filename).matches();
    }

    static LocalNpcSkin parse(String text) {
        boolean slim = text.regionMatches(true, 0, "slim:", 0, 5);
        String filename = slim ? text.substring(5) : text;
        return isValidFilename(filename) ? new LocalNpcSkin(filename, slim) : null;
    }

    String token() {
        return "SKIN:" + (slim ? "slim:" : "") + filename;
    }
}
