package com.pla.smart_npc.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SmartNpcClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue NPC_CHAT_DIALOGUE_MODE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        NPC_CHAT_DIALOGUE_MODE = builder.comment("Show NPC speech as centered subtitles instead of in the chat feed.",
                "Applies only to this client. The subtitles stay visible when F1 hides the HUD.")
                .define("npc_chat_dialogue_mode", false);
        SPEC = builder.build();
    }

    private SmartNpcClientConfig() {}
}
