package com.pla.smart_npc.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.platform.event.NpcClientEvents.ClientPlayerNetworkEvent;
import net.minecraft.client.renderer.MultiBufferSource;

/** Legacy adapter types retained for loaders with a compatible YSM release. */
public final class YesSteveModelClientCompat {
    private YesSteveModelClientCompat() {
    }

    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
    }

    public interface DisplayProxy {
    }

    public interface Renderer {
        boolean render(PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light);
    }
}
