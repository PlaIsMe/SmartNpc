package com.pla.smart_npc.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer;
import com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    // The outer NPC renderer owns the name, including stealth and inspector overrides.
    @Inject(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V", at = @At("HEAD"), cancellable = true)
    private void smartNpc$skipDisplayName(AbstractClientPlayer player, Component name, PoseStack poses, MultiBufferSource buffers, int light, float partialTick, CallbackInfo ci) {
        if (player instanceof NpcDisplayPlayer) {
            ci.cancel();
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void player_npc$hideInspectatorLocalPlayer(
            AbstractClientPlayer player,
            float entityYaw,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        if (SmartNpcInspectorOverlay.shouldHideInspectatorLocalPlayer(player)) {
            ci.cancel();
        }
    }
}
