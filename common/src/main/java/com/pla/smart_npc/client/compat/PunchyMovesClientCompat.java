package com.pla.smart_npc.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay;
import com.pla.smart_npc.compat.ysm.YsmBaseModels;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.mixin.FishingHookAccessor;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/** Uses the player renderer hooks installed by Punchy Moves and Expressions, with no dependency on their internals. */
public final class PunchyMovesClientCompat {
    private static final boolean INSTALLED = Platform.isModLoaded("punchy_moves");
    private static final Map<PlayerNpcEntity, NpcDisplayPlayer> DISPLAYS = new WeakHashMap<>();
    private boolean failed;

    public static void onLogout() {
        DISPLAYS.clear();
    }

    public boolean renderOrUseYsm(YesSteveModelClientCompat ysm, PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        if (!INSTALLED || failed || !SmartNpcCompatConfig.PUNCHY_MOVES_ENABLED.get()) {
            return ysm.render(npc, yaw, partialTick, poses, buffers, light);
        }
        if (SmartNpcInspectorOverlay.shouldRenderInspectatorCameraTargetBody(npc)) {
            return false;
        }
        // Only a loaded custom rig or active YSM emote needs YSM's skeleton. Base skins use the player path.
        boolean nativeRig = npc.isYsmActive() && (!YsmBaseModels.isBaseModel(npc.getYsmModelId()) || !npc.getYsmEmote().isEmpty());
        if (nativeRig && ysm.render(npc, yaw, partialTick, poses, buffers, light)) {
            return true;
        }
        if (BetterCombatClientCompat.hasActiveAttackAnimation(npc)) {
            return false;
        }
        try {
            NpcDisplayPlayer player = DISPLAYS.computeIfAbsent(npc, NpcDisplayPlayer::new);
            player.copyFrom(npc);
            // Vanilla player animations read Player.fishing. Only the real NPC bobber is spawned and rendered.
            if (player.isFishingRodCast(InteractionHand.MAIN_HAND) || player.isFishingRodCast(InteractionHand.OFF_HAND)) {
                if (player.fishing == null) {
                    player.fishing = new FishingHook(EntityType.FISHING_BOBBER, player.level());
                    player.fishing.setOwner(player);
                }
                PlayerNpcFishingBobberEntity bobber = npc.getClientFishingBobber();
                ((FishingHookAccessor) player.fishing).smartNpc$setBiting(bobber != null && bobber.isReadyToCatch());
                if (bobber != null) {
                    player.fishing.setPos(bobber.position());
                }
            } else {
                player.fishing = null;
            }
            // Expressions registers its face layer on the dispatcher's live renderers at resource reload.
            EntityRenderer<? super NpcDisplayPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
            PoseStack isolated = new PoseStack();
            isolated.last().pose().set(poses.last().pose());
            isolated.last().normal().set(poses.last().normal());
            // The dispatcher already handled the NPC. Run the player's own offset hook exactly once.
            Vec3 offset = renderer.getRenderOffset(player, partialTick);
            isolated.translate(offset.x, offset.y, offset.z);
            renderer.render(player, yaw, partialTick, isolated, buffers, light);
            return true;
        } catch (LinkageError | RuntimeException error) {
            failed = true;
            DISPLAYS.clear();
            SmartNpc.LOGGER.warn("Smart NPC could not render with Punchy Moves. Falling back to the normal NPC renderer.", error);
            return !nativeRig && ysm.render(npc, yaw, partialTick, poses, buffers, light);
        }
    }
}
