package com.pla.smart_npc.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.pla.smart_npc.client.gui.NpcDialogueOverlay;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
    @WrapOperation(method = "handleSystemMessage", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addServerSystemMessage(Lnet/minecraft/network/chat/Component;)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addClientSystemMessage(Lnet/minecraft/network/chat/Component;)V")
    })
    private void smartNpc$routeSpeech(ChatComponent chat, Component message, Operation<Void> original) {
        if (!NpcDialogueOverlay.receive(message)) {
            original.call(chat, message);
        }
    }
}
