package com.pla.smart_npc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pla.smart_npc.client.gui.NpcDialogueOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    // The final GUI flush happens even when F1 skips the HUD render.
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;flush()V", ordinal = 1))
    private void smartNpc$drawDialogue(GuiGraphics graphics, Operation<Void> original) {
        NpcDialogueOverlay.render(graphics);
        original.call(graphics);
    }
}
