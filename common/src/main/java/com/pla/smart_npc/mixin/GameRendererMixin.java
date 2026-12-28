package com.pla.smart_npc.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.pla.smart_npc.client.gui.NpcDialogueOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    // GUI submission still runs when F1 skips the HUD.
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private void smartNpc$drawDialogue(CallbackInfo callback, @Local GuiGraphics graphics) {
        NpcDialogueOverlay.render(graphics);
    }
}
