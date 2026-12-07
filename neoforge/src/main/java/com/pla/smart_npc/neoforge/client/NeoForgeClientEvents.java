package com.pla.smart_npc.neoforge.client;

import com.pla.smart_npc.platform.event.*;
import com.pla.smart_npc.client.gui.AiSetupClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@net.neoforged.fml.common.EventBusSubscriber(modid="smart_npc", value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class NeoForgeClientEvents {
    public static void registerConfigScreen(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> AiSetupClient.screen(parent));
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        var screen = event.getScreen();
        if (screen instanceof OptionsScreen || screen instanceof PauseScreen) {
            event.addListener(Button.builder(Component.translatable("smart_npc.ai.settings_short"), button -> Minecraft.getInstance().setScreen(AiSetupClient.screen(screen))).bounds(screen.width - 108, 7, 100, 20).build());
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onYesSteveModelClientCompat_onLogout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        var shared=new NpcClientEvents.ClientPlayerNetworkEvent.LoggingOut();
        NpcClientEventHooks.fire(shared);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onSmartNpcInspectorOverlay_onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var shared=new NpcClientEvents.ClientTickEvent.Post();
        com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay.onClientTick(shared);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onSmartNpcInspectorOverlay_onScreenOpening(net.neoforged.neoforge.client.event.ScreenEvent.Opening event) {
        var shared=new NpcClientEvents.ScreenEvent.Opening(event.getNewScreen());
        shared.setCanceled(event.isCanceled());
        com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay.onScreenOpening(shared);
        event.setCanceled(shared.isCanceled());
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onSmartNpcInspectorOverlay_onMovementInputUpdate(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        var shared=new NpcClientEvents.MovementInputUpdateEvent(event.getEntity(),event.getInput());
        com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay.onMovementInputUpdate(shared);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onSmartNpcInspectorOverlay_onRenderGuiOverlayPre(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
        var shared=new NpcClientEvents.RenderGuiLayerEvent.Pre(event.getName());
        shared.setCanceled(event.isCanceled());
        com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay.onRenderGuiOverlayPre(shared);
        event.setCanceled(shared.isCanceled());
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onSmartNpcInspectorOverlay_onRenderGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        var shared=new NpcClientEvents.RenderGuiEvent.Post(event.getGuiGraphics());
        com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay.onRenderGui(shared);
    }

}
