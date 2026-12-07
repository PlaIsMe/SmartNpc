package com.pla.smart_npc.fabric;
import com.pla.smart_npc.client.SmartNpcClientItemProperties;
import com.pla.smart_npc.client.gui.AiSetupClient;
import com.pla.smart_npc.client.gui.InventoryViewerScreen;
import com.pla.smart_npc.client.renderer.FakePlayerRenderer;
import com.pla.smart_npc.client.renderer.PlayerNpcFishingBobberRenderer;
import com.pla.smart_npc.init.SmartNpcModEntities;
import com.pla.smart_npc.init.SmartNpcModMenus;
import com.pla.smart_npc.platform.event.*;
import dev.architectury.registry.menu.MenuRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
public final class SmartNpcFabricClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof OptionsScreen || screen instanceof PauseScreen) {
                Screens.getWidgets(screen).add(Button.builder(Component.translatable("smart_npc.ai.settings_short"), button -> client.gui.setScreen(AiSetupClient.screen(screen))).bounds(width - 108, 7, 100, 20).build());
            }
        });
        EntityRendererRegistry.register(SmartNpcModEntities.PLAYER_NPC.get(), FakePlayerRenderer::new);
        EntityRendererRegistry.register(SmartNpcModEntities.PLAYER_NPC_FISHING_BOBBER.get(), PlayerNpcFishingBobberRenderer::new);
        net.minecraft.client.gui.screens.MenuScreens.register(SmartNpcModMenus.INVENTORY_VIEWER.get(), InventoryViewerScreen::new);
        SmartNpcClientItemProperties.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> NpcClientEventHooks.fire(new NpcClientEvents.ClientTickEvent.Post()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NpcClientEventHooks.fire(new NpcClientEvents.ClientPlayerNetworkEvent.LoggingOut()));
        HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath("smart_npc", "inspector"), (graphics, partialTick) -> NpcClientEventHooks.fire(new NpcClientEvents.RenderGuiEvent.Post(graphics)));
    }
}
