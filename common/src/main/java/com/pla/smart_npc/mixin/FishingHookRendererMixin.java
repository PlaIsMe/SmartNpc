package com.pla.smart_npc.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer.ReelingFishingHook;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(FishingHookRenderer.class)
abstract class FishingHookRendererMixin {
    @ModifyArgs(
            method = "render(Lnet/minecraft/world/entity/projectile/FishingHook;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/FishingHookRenderer;stringVertex(FFFLcom/mojang/blaze3d/vertex/VertexConsumer;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;FF)V"))
    private void smartNpc$retractLine(Args args, FishingHook hook, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        if (hook instanceof ReelingFishingHook reel) {
            float progress = reel.progress();
            args.set(5, Mth.lerp(progress, args.<Float>get(5), 1.0F));
            args.set(6, Mth.lerp(progress, args.<Float>get(6), 1.0F));
        }
    }
}
