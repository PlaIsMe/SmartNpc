package com.pla.smart_npc.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SmartNpcCompatConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue PUNCHY_MOVES_ENABLED;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("punchy_moves");
        PUNCHY_MOVES_ENABLED = builder.comment("Use installed Punchy Moves and its active animation pack for NPC player skins (client only).")
                .define("enabled", true);
        builder.pop();
        SPEC = builder.build();
    }

    private SmartNpcCompatConfig() {}
}
