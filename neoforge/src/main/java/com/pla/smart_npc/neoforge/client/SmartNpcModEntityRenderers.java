package com.pla.smart_npc.neoforge.client;

import com.pla.smart_npc.client.gui.InventoryViewerScreen;
import com.pla.smart_npc.client.renderer.FakePlayerRenderer;
import com.pla.smart_npc.client.renderer.PlayerNpcFishingBobberRenderer;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.init.SmartNpcModEntities;
import com.pla.smart_npc.init.SmartNpcModMenus;
import com.pla.smart_npc.inventory.InventoryViewerMenu;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

public class SmartNpcModEntityRenderers {

    @SubscribeEvent
    public static void registerClientEntries(RegisterEvent event) {
        EntityRendererProvider<PlayerNpcEntity> npcRenderer = FakePlayerRenderer::new;
        EntityRendererProvider<PlayerNpcFishingBobberEntity> bobberRenderer = PlayerNpcFishingBobberRenderer::new;
        MenuScreens.ScreenConstructor<InventoryViewerMenu, InventoryViewerScreen> inspectorScreen = InventoryViewerScreen::new;
        event.register(ClientRegistries.ENTITY_RENDERER, SmartNpcModEntities.PLAYER_NPC.getId(), () -> npcRenderer);
        event.register(ClientRegistries.ENTITY_RENDERER, SmartNpcModEntities.PLAYER_NPC_FISHING_BOBBER.getId(), () -> bobberRenderer);
        event.register(ClientRegistries.MENU_SCREEN, SmartNpcModMenus.INVENTORY_VIEWER.getId(), () -> inspectorScreen);
    }
}
