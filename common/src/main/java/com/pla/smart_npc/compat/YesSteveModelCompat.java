package com.pla.smart_npc.compat;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.platform.event.NpcEvents.ServerAboutToStartEvent;
import com.pla.smart_npc.platform.event.NpcEvents.ServerStoppedEvent;

/** Legacy YSM entry points for 1.21.4, which has no compatible YSM release. */
public final class YesSteveModelCompat {
    public static final String MOD_ID = "yes_steve_model";

    private YesSteveModelCompat() {
    }

    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
    }

    public static void onServerStopped(ServerStoppedEvent event) {
    }

    public static boolean isSupported() {
        return false;
    }

    public static boolean isEnabled() {
        return false;
    }

    public static void refreshAvailability(PlayerNpcEntity npc) {
        if (npc.isYsmActive()) npc.setYsmActive(false);
    }

    public static int playRandomEmote(PlayerNpcEntity npc, int ticks) {
        return playRequestedEmote(npc, ticks, false);
    }

    public static int playRequestedEmote(PlayerNpcEntity npc, int ticks, boolean preferDance) {
        return 0;
    }

    public record ModelChoice(String modelId, String texture) {
    }
}
