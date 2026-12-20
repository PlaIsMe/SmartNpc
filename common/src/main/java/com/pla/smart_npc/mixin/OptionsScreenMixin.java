package com.pla.smart_npc.mixin;

import com.pla.smart_npc.client.gui.AiConfigButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin {
    @Inject(method = "repositionElements", at = @At("RETURN"))
    private void smartNpc$repositionAiConfigButton(CallbackInfo ci) {
        Screen screen = (OptionsScreen) (Object) this;
        for (var child : screen.children()) {
            if (child instanceof AiConfigButton button) {
                button.updatePosition(screen);
                return;
            }
        }
    }
}
