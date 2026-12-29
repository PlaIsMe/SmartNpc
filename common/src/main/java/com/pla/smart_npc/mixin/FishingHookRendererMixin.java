package com.pla.smart_npc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer.ReelingFishingHook;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHookRenderer.class)
abstract class FishingHookRendererMixin {
    @WrapOperation(
            method = "render(Lnet/minecraft/world/entity/projectile/FishingHook;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/FishingHookRenderer;stringVertex(FFFLcom/mojang/blaze3d/vertex/VertexConsumer;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;FF)V"))
    private void smartNpc$retractLine(float x, float y, float z, VertexConsumer buffer, PoseStack.Pose pose, float from, float to,
                                     Operation<Void> original, FishingHook hook) {
        if (hook instanceof ReelingFishingHook reel) {
            float progress = reel.progress();
            from = Mth.lerp(progress, from, 1.0F);
            to = Mth.lerp(progress, to, 1.0F);
        }
        original.call(x, y, z, buffer, pose, from, to);
    }
}
