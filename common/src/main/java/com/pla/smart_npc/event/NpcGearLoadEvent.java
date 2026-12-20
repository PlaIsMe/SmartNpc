package com.pla.smart_npc.event;

import com.pla.smart_npc.platform.event.NpcEvents.AddReloadListenerEvent;
import net.minecraft.resources.ResourceLocation;

import com.pla.smart_npc.util.EquipmentDataLoader;
import com.pla.smart_npc.util.GeneratedInventoryDataLoader;
import com.pla.smart_npc.util.PlayerNpcChatTemplateLoader;
import com.pla.smart_npc.util.PlayerNpcBuildLayoutLoader;

public class NpcGearLoadEvent {
    public void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(ResourceLocation.fromNamespaceAndPath("smart_npc", "mobs_equipment"), new EquipmentDataLoader());
        event.addListener(ResourceLocation.fromNamespaceAndPath("smart_npc", "generated_inventory"), new GeneratedInventoryDataLoader());
        event.addListener(ResourceLocation.fromNamespaceAndPath("smart_npc", "builds"), new PlayerNpcBuildLayoutLoader());
        event.addListener(ResourceLocation.fromNamespaceAndPath("smart_npc", "chat"), new PlayerNpcChatTemplateLoader());
    }
}
