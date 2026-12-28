package com.pla.smart_npc.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay;
import com.pla.smart_npc.compat.ysm.YsmBaseModels;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcEntity.ClientFishingReel;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.mixin.FishingHookAccessor;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Uses the player renderer hooks installed by Punchy Moves and Expressions, with no dependency on their internals. */
public final class PunchyMovesClientCompat {
    private static final boolean INSTALLED = Platform.isModLoaded("punchy_moves");
    private static final Map<PlayerNpcEntity, NpcDisplayPlayer> DISPLAYS = new WeakHashMap<>();
    private static final VertexConsumer HIDDEN_REEL_FLOAT = VertexMultiConsumer.create(new VertexConsumer[0]);
    private static final float REEL_LINE_TICKS = 10.0F;
    private boolean failed;
    private boolean fishingRenderFailed;

    public static void onLogout() {
        DISPLAYS.clear();
    }

    public boolean renderOrUseYsm(YesSteveModelClientCompat ysm, PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        if (!isEnabled()) {
            return ysm.render(npc, yaw, partialTick, poses, buffers, light);
        }
        if (SmartNpcInspectorOverlay.shouldRenderInspectatorCameraTargetBody(npc)) {
            return false;
        }
        // Only a loaded custom rig or active YSM emote needs YSM's skeleton. Base skins use the player path.
        boolean nativeRig = usesNativeRig(npc);
        if (nativeRig && ysm.render(npc, yaw, partialTick, poses, buffers, light)) {
            DISPLAYS.remove(npc);
            return true;
        }
        if (BetterCombatClientCompat.hasActiveAttackAnimation(npc)) {
            return false;
        }
        try {
            PlayerNpcFishingBobberEntity bobber = npc.getClientFishingBobber();
            ClientFishingReel reel = activeReel(npc, bobber);
            NpcDisplayPlayer player = syncDisplay(npc, bobber, reel);
            // Expressions registers its face layer on the dispatcher's live renderers at resource reload.
            EntityRenderer<? super NpcDisplayPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
            PoseStack isolated = new PoseStack();
            isolated.last().pose().set(poses.last().pose());
            isolated.last().normal().set(poses.last().normal());
            // The dispatcher already handled the NPC. Run the player's own offset hook exactly once.
            Vec3 offset = renderer.getRenderOffset(player, partialTick);
            isolated.translate(offset.x, offset.y, offset.z);
            renderer.render(player, yaw, partialTick, isolated, buffers, light);
            if (reel != null && !fishingRenderFailed) {
                renderReelingLine(npc, player, reel, partialTick, poses, buffers, light);
            }
            return true;

        } catch (LinkageError | RuntimeException error) {
            failed = true;
            DISPLAYS.clear();
            SmartNpc.LOGGER.warn("Smart NPC could not render with Punchy Moves. Falling back to the normal NPC renderer.", error);
            return !nativeRig && ysm.render(npc, yaw, partialTick, poses, buffers, light);
        }
    }

    public boolean renderFishingBobber(PlayerNpcEntity npc, PlayerNpcFishingBobberEntity bobber, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        InteractionHand hand = bobber.getCastHand();
        if (!isEnabled() || fishingRenderFailed
                || SmartNpcInspectorOverlay.shouldRenderInspectatorCameraTargetBody(npc)
                || BetterCombatClientCompat.hasActiveAttackAnimation(npc)
                || (usesNativeRig(npc) && !DISPLAYS.containsKey(npc))) {
            return false;
        }
        if (activeReel(npc, bobber) != null) {
            return true;
        }
        if (!npc.isFishingRodCast(hand) || (npc.getMainHandItem().is(Items.FISHING_ROD) != (hand == InteractionHand.MAIN_HAND))) {
            return false;
        }
        try {
            FishingHook hook = syncDisplay(npc, bobber, null).fishing;

            if (hook == null || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(hook) instanceof FishingHookRenderer renderer)) {
                return false;
            }
            // Punchy attaches the line to the animated rod inside the vanilla renderer.
            PoseStack isolated = new PoseStack();
            isolated.last().pose().set(poses.last().pose());
            isolated.last().normal().set(poses.last().normal());
            renderer.render(hook, yaw, partialTick, isolated, buffers, light);
            return true;
        } catch (LinkageError | RuntimeException error) {
            fishingRenderFailed = true;
            SmartNpc.LOGGER.warn("Smart NPC could not render the animated fishing line. Using the normal fishing line.", error);
            return false;
        }
    }

    private void renderReelingLine(PlayerNpcEntity npc, NpcDisplayPlayer player, ClientFishingReel reel, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
        float progress = Mth.clamp((npc.level().getGameTime() - reel.startedAt() + partialTick) / REEL_LINE_TICKS, 0.0F, 1.0F);
        if (progress >= 1.0F) return;
        try {
            FishingHook hook = player.reelingHook(reel.position(), progress);
            if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(hook) instanceof FishingHookRenderer renderer)) return;
            Vec3 relative = reel.position().subtract(npc.getPosition(partialTick));
            PoseStack isolated = new PoseStack();
            isolated.last().pose().set(poses.last().pose());
            isolated.last().normal().set(poses.last().normal());
            isolated.translate(relative.x, relative.y, relative.z);
            // Let Punchy supply the moving tip, then draw only the part of its line that has not reeled in.
            renderer.render(hook, 0.0F, partialTick, isolated,
                    type -> type == RenderType.lineStrip() ? buffers.getBuffer(type) : HIDDEN_REEL_FLOAT, light);
        } catch (LinkageError | RuntimeException error) {
            fishingRenderFailed = true;
            SmartNpc.LOGGER.warn("Smart NPC could not render the retracting fishing line.", error);
        }
    }

    private boolean isEnabled() {
        return INSTALLED && !failed && SmartNpcCompatConfig.PUNCHY_MOVES_ENABLED.get();
    }

    private static boolean usesNativeRig(PlayerNpcEntity npc) {
        return npc.isYsmActive() && (!YsmBaseModels.isBaseModel(npc.getYsmModelId()) || !npc.getYsmEmote().isEmpty());
    }

    private static @Nullable ClientFishingReel activeReel(PlayerNpcEntity npc, @Nullable PlayerNpcFishingBobberEntity bobber) {
        ClientFishingReel reel = npc.getClientFishingReel();
        if (reel == null || npc.isUsingItem() || (bobber != null && bobber.getId() != reel.bobberId())) {
            return null;
        }
        return reel;
    }

    private static NpcDisplayPlayer syncDisplay(PlayerNpcEntity npc, @Nullable PlayerNpcFishingBobberEntity bobber, @Nullable ClientFishingReel reel) {
        NpcDisplayPlayer player = DISPLAYS.computeIfAbsent(npc, NpcDisplayPlayer::new);
        player.copyFrom(npc, reel != null ? reel.rod() : null);
        player.copyClimbingPose(npc);
        if (!player.isFishingRodCast(InteractionHand.MAIN_HAND) && !player.isFishingRodCast(InteractionHand.OFF_HAND)) {
            player.fishing = null;
            return player;
        }
        if (player.fishing == null) {
            player.fishing = new FishingHook(EntityType.FISHING_BOBBER, player.level());
            player.fishing.setOwner(player);
        }
        FishingHook hook = player.fishing;
        ((FishingHookAccessor) hook).smartNpc$setBiting(bobber != null && bobber.isReadyToCatch());
        if (bobber != null) {
            hook.setPos(bobber.position());
            hook.xo = bobber.xo;
            hook.yo = bobber.yo;
            hook.zo = bobber.zo;
        }
        return player;
    }
}
