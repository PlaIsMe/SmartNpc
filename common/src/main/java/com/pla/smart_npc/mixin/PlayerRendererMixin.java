package com.pla.smart_npc.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import com.pla.smart_npc.client.renderer.FakePlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"), cancellable = true)
    private void player_npc$hideInspectatorLocalPlayer(LivingEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo callback) {
        var player = Minecraft.getInstance().player;
        if (player != null && !(state instanceof FakePlayerRenderState) && state instanceof PlayerRenderState avatar && avatar.id == player.getId() && SmartNpcInspectorOverlay.shouldHideInspectatorLocalPlayer(player)) {
            callback.cancel();
        }
    }
}
