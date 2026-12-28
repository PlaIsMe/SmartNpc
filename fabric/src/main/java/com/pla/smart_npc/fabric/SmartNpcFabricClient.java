package com.pla.smart_npc.fabric;

import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.gui.AiConfigButton;
import com.pla.smart_npc.client.SmartNpcClientItemProperties;
import com.pla.smart_npc.client.gui.InventoryViewerScreen;
import com.pla.smart_npc.client.renderer.FakePlayerRenderer;
import com.pla.smart_npc.client.renderer.PlayerNpcFishingBobberRenderer;
import com.pla.smart_npc.config.SmartNpcClientConfig;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.config.SmartNpcConfigFiles;
import com.pla.smart_npc.init.SmartNpcModEntities;
import com.pla.smart_npc.init.SmartNpcModMenus;
import com.pla.smart_npc.platform.event.*;
import dev.architectury.registry.menu.MenuRegistry;
import fuzs.forgeconfigapiport.fabric.api.v5.ConfigRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.neoforged.fml.config.ModConfig;

public final class SmartNpcFabricClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ConfigRegistry.INSTANCE.register(SmartNpc.MODID, ModConfig.Type.CLIENT, SmartNpcClientConfig.SPEC, SmartNpcConfigFiles.CLIENT);
        ConfigRegistry.INSTANCE.register(SmartNpc.MODID, ModConfig.Type.CLIENT, SmartNpcCompatConfig.SPEC, SmartNpcConfigFiles.COMPATIBILITY);
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            AiConfigButton button = AiConfigButton.create(screen);
            if (button != null) net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(button);
        });
        EntityRendererRegistry.register(SmartNpcModEntities.PLAYER_NPC.get(), FakePlayerRenderer::new);
        EntityRendererRegistry.register(SmartNpcModEntities.PLAYER_NPC_FISHING_BOBBER.get(), PlayerNpcFishingBobberRenderer::new);
        net.minecraft.client.gui.screens.MenuScreens.register(SmartNpcModMenus.INVENTORY_VIEWER.get(), InventoryViewerScreen::new);
        SmartNpcClientItemProperties.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> NpcClientEventHooks.fire(new NpcClientEvents.ClientTickEvent.Post()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NpcClientEventHooks.fire(new NpcClientEvents.ClientPlayerNetworkEvent.LoggingOut()));
        HudRenderCallback.EVENT.register((graphics, partialTick) -> NpcClientEventHooks.fire(new NpcClientEvents.RenderGuiEvent.Post(graphics)));
    }
}
