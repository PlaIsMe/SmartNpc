package com.pla.smart_npc.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.pla.smart_npc.client.gui.NpcDialogueOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    // GUI extraction still runs when F1 skips the HUD.
    @Inject(method = "extractGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;applyCursor(Lcom/mojang/blaze3d/platform/Window;)V"))
    private void smartNpc$extractDialogue(CallbackInfo callback, @Local GuiGraphicsExtractor graphics) {
        NpcDialogueOverlay.extract(graphics);
    }
}
