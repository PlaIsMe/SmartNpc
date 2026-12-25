package com.pla.smart_npc.mixin.neoforge;

import com.pla.smart_npc.ai.AiChatService;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerChatBroadcastMixin {
    @Shadow public ServerPlayer player;

    // NeoForge's ServerChatEvent runs during asynchronous decoration, before filtering and broadcast.
    @Inject(method = "broadcastChatMessage", at = @At("TAIL"))
    private void smartNpc$afterChatBroadcast(PlayerChatMessage message, CallbackInfo ci) {
        if (message.filterMask().isEmpty()) AiChatService.chat(player, message.decoratedContent().getString());
    }
}
