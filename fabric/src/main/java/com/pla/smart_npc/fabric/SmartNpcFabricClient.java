package com.pla.smart_npc.fabric;

import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.gui.AiConfigButton;
import com.pla.smart_npc.client.SmartNpcClientItemProperties;
import com.pla.smart_npc.client.gui.InventoryViewerScreen;
import com.pla.smart_npc.client.renderer.FakePlayerRenderer;
import com.pla.smart_npc.client.renderer.PlayerNpcFishingBobberRenderer;
import com.pla.smart_npc.config.SmartNpcClientConfig;
import com.pla.smart_npc.config.SmartNpcConfigFiles;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.init.SmartNpcModEntities;
import com.pla.smart_npc.init.SmartNpcModMenus;
import com.pla.smart_npc.inventory.InventoryViewerMenu;
import com.pla.smart_npc.platform.event.*;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;

public final class SmartNpcFabricClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ConfigRegistry.INSTANCE.register(SmartNpc.MODID, ModConfig.Type.CLIENT, SmartNpcClientConfig.SPEC, SmartNpcConfigFiles.CLIENT);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            AiConfigButton button = AiConfigButton.create(screen);
            if (button != null) Screens.getWidgets(screen).add(button);
        });
        EntityRendererProvider<PlayerNpcEntity> npcRenderer = FakePlayerRenderer::new;
        EntityRendererProvider<PlayerNpcFishingBobberEntity> bobberRenderer = PlayerNpcFishingBobberRenderer::new;
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, SmartNpcModEntities.PLAYER_NPC.getId(), npcRenderer);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, SmartNpcModEntities.PLAYER_NPC_FISHING_BOBBER.getId(), bobberRenderer);
        MenuScreens.ScreenConstructor<InventoryViewerMenu, InventoryViewerScreen> inspectorScreen = InventoryViewerScreen::new;
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, SmartNpcModMenus.INVENTORY_VIEWER.getId(), inspectorScreen);
        SmartNpcClientItemProperties.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> NpcClientEventHooks.fire(new NpcClientEvents.ClientTickEvent.Post()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NpcClientEventHooks.fire(new NpcClientEvents.ClientPlayerNetworkEvent.LoggingOut()));
        HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("smart_npc", "inspector"), graphics -> NpcClientEventHooks.fire(new NpcClientEvents.RenderGuiEvent.Post(graphics)));
    }
}
