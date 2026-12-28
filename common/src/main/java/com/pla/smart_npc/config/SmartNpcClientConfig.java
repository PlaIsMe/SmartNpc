package com.pla.smart_npc.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class SmartNpcClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue NPC_CHAT_DIALOGUE_MODE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        NPC_CHAT_DIALOGUE_MODE = builder.comment("Show NPC speech as centered subtitles instead of in the chat feed.",
                "Applies only to this client. The subtitles stay visible when F1 hides the HUD.")
                .define("npc_chat_dialogue_mode", false);
        SPEC = builder.build();
    }

    private SmartNpcClientConfig() {}
}
