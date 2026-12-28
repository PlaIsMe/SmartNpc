package com.pla.smart_npc.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.pla.smart_npc.client.gui.NpcDialogueOverlay;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class NpcDialogueGuiMixin {
    // GUI extraction still runs when F1 skips the HUD.
    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;applyCursor(Lcom/mojang/blaze3d/platform/Window;)V"))
    private void smartNpc$extractDialogue(CallbackInfo callback, @Local GuiGraphicsExtractor graphics) {
        NpcDialogueOverlay.extract(graphics);
    }
}
