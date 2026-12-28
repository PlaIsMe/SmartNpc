package com.pla.smart_npc.mixin;

import com.pla.smart_npc.client.gui.NpcDialogueOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    // F3+D calls the same clear path as vanilla chat resets.
    @Inject(method = "clearMessages", at = @At("TAIL"))
    private void smartNpc$clearDialogue(boolean clearSentMessages, CallbackInfo ci) {
        NpcDialogueOverlay.clear();
    }
}
