package com.pla.smart_npc.mixin;

import com.pla.smart_npc.client.compat.NpcDisplayPlayer;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "punchymoves.client.animation.LocomotionController", remap = false)
abstract class PunchyLocomotionControllerMixin {
    @Unique
    private boolean smartNpc$requestedEmote;

    @ModifyVariable(method = "tick", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private String smartNpc$queueEmote(String requested, AbstractClientPlayer player) {
        if (player instanceof NpcDisplayPlayer npc) {
            String clip = npc.takePunchyEmote();
            if (clip != null) {
                this.smartNpc$requestedEmote = true;
                return clip;
            }
        }
        return requested;
    }

    @ModifyVariable(method = "tickAmbientAnimations", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private boolean smartNpc$allowGreeting(boolean stationary, AbstractClientPlayer player) {
        // Let Punchy's stationary check cancel the greeting when the server ends our emote.
        if (this.smartNpc$requestedEmote && player instanceof NpcDisplayPlayer npc && !npc.hasPunchyEmote()) {
            this.smartNpc$requestedEmote = false;
            return false;
        }
        return stationary;
    }
}
