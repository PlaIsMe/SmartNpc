package com.pla.smart_npc.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.renderer.FakePlayerRenderState;
import com.pla.smart_npc.client.renderer.PlayerNpcFishingBobberRenderer;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcEntity.ClientFishingReel;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.mixin.FishingHookAccessor;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Uses the player renderer hooks installed by Punchy Moves and Expressions, with no dependency on their internals. */
public final class PunchyMovesClientCompat {
    public record Frame(AvatarRenderer<?> renderer, AvatarRenderState state, Vec3 offset, @Nullable ReelingLine reel) {}

    private static final boolean INSTALLED = Platform.isModLoaded("punchy_moves");
    private static final Map<PlayerNpcEntity, NpcDisplayPlayer> DISPLAYS = new WeakHashMap<>();
    private static final float REEL_LINE_TICKS = 10.0F;
    private boolean failed;
    private boolean fishingLineFailed;

    public static void onLogout() {
        DISPLAYS.clear();
    }

    public @Nullable Frame extract(PlayerNpcEntity npc, FakePlayerRenderState npcState, Vec3 npcOffset) {
        if (!isEnabledFor(npc)) return null;
        try {
            PlayerNpcFishingBobberEntity bobber = npc.getClientFishingBobber();
            ClientFishingReel reel = activeReel(npc, bobber);
            NpcDisplayPlayer player = syncDisplay(npc, bobber, reel);
            // Expressions registers its face layer on the dispatcher's live renderers at resource reload.
            var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
            if (!(renderer instanceof AvatarRenderer<?> avatar)
                    || !(renderer.createRenderState(player, npcState.partialTick) instanceof AvatarRenderState state)) {
                return null;
            }
            state.nameTag = null;
            state.scoreText = null;
            state.capeFlap = npcState.capeFlap;
            state.capeLean = npcState.capeLean;
            state.capeLean2 = npcState.capeLean2;
            // The display player never ticks its wing animation. Use the NPC's live equipment and wing pose.
            state.chestEquipment = npcState.chestEquipment;
            state.elytraRotX = npcState.elytraRotX;
            state.elytraRotY = npcState.elytraRotY;
            state.elytraRotZ = npcState.elytraRotZ;
            // The dispatcher applies the NPC renderer's offset when it submits this frame.
            ReelingLine line = extractReelingLine(npc, npcState, npcOffset, player, reel);
            return new Frame(avatar, state, avatar.getRenderOffset(state).subtract(npcOffset), line);
        } catch (LinkageError | RuntimeException error) {
            disable(error);
            return null;
        }
    }

    public @Nullable Vec3 getFishingLineOffset(PlayerNpcEntity npc, PlayerNpcFishingBobberEntity bobber, float partialTick) {
        InteractionHand hand = bobber.getCastHand();
        if (fishingLineFailed || !isEnabledFor(npc) || !npc.isFishingRodCast(hand)) return null;
        try {
            NpcDisplayPlayer player = syncDisplay(npc, bobber, null);
            FishingHook hook = player.fishing;
            HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
            if (hook == null || FishingHookRenderer.getHoldingArm(player) != arm
                    || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(hook) instanceof FishingHookRenderer renderer)) {
                return null;
            }
            // Punchy hooks the vanilla line extraction to find the animated rod tip.
            return renderer.createRenderState(hook, partialTick).lineOriginOffset;
        } catch (LinkageError | RuntimeException error) {
            fishingLineFailed = true;
            SmartNpc.LOGGER.warn("Smart NPC could not sample the animated fishing rod tip. Using the normal fishing line.", error);
            return null;
        }
    }

    private boolean isEnabledFor(PlayerNpcEntity npc) {
        return INSTALLED && !failed && SmartNpcCompatConfig.PUNCHY_MOVES_ENABLED.get()
                && !BetterCombatClientCompat.hasActiveAttackAnimation(npc);
    }

    private static @Nullable ClientFishingReel activeReel(PlayerNpcEntity npc, @Nullable PlayerNpcFishingBobberEntity bobber) {
        ClientFishingReel reel = npc.getClientFishingReel();
        if (reel == null || npc.isUsingItem() || (bobber != null && bobber.getId() != reel.bobberId())) {
            return null;
        }
        return reel;
    }

    private @Nullable ReelingLine extractReelingLine(PlayerNpcEntity npc, FakePlayerRenderState state, Vec3 npcOffset, NpcDisplayPlayer player, @Nullable ClientFishingReel reel) {
        if (reel == null || fishingLineFailed) return null;
        float progress = Mth.clamp((npc.level().getGameTime() - reel.startedAt() + state.partialTick) / REEL_LINE_TICKS, 0.0F, 1.0F);
        if (progress >= 1.0F) return null;
        try {
            FishingHook hook = player.reelingHook(reel.position());
            if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(hook) instanceof FishingHookRenderer renderer)) return null;
            Vec3 lineOffset = renderer.createRenderState(hook, state.partialTick).lineOriginOffset;
            Vec3 offset = reel.position().subtract(state.x, state.y, state.z).subtract(npcOffset);
            return new ReelingLine(offset, lineOffset, progress);
        } catch (LinkageError | RuntimeException error) {
            fishingLineFailed = true;
            SmartNpc.LOGGER.warn("Smart NPC could not render the retracting fishing line.", error);
            return null;
        }
    }

    private record ReelingLine(Vec3 offset, Vec3 lineOffset, float progress) {
        private void submit(PoseStack poses, SubmitNodeCollector collector) {
            poses.pushPose();
            try {
                poses.translate(offset.x, offset.y, offset.z);
                PlayerNpcFishingBobberRenderer.submitLine(poses, collector, lineOffset, progress);
            } finally {
                poses.popPose();
            }
        }
    }

    private static NpcDisplayPlayer syncDisplay(PlayerNpcEntity npc, @Nullable PlayerNpcFishingBobberEntity bobber, @Nullable ClientFishingReel reel) {
        NpcDisplayPlayer player = DISPLAYS.computeIfAbsent(npc, NpcDisplayPlayer::new);
        player.copyFrom(npc, reel != null ? reel.rod() : null);
        if (!player.isFishingRodCast(InteractionHand.MAIN_HAND) && !player.isFishingRodCast(InteractionHand.OFF_HAND)) {
            player.fishing = null;
            return player;
        }
        // The player renderer uses this untracked hook as animation input. The NPC bobber remains visible.
        if (player.fishing == null) {
            player.fishing = new FishingHook(EntityTypes.FISHING_BOBBER, player.level());
            player.fishing.setId(NpcDisplayPlayer.nextDisplayId());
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

    public boolean submit(@Nullable Frame frame, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (failed || frame == null) return false;
        try {
            PoseStack isolated = new PoseStack();
            isolated.last().pose().set(poses.last().pose());
            isolated.last().normal().set(poses.last().normal());
            Vec3 offset = frame.offset();
            isolated.translate(offset.x, offset.y, offset.z);
            frame.renderer().submit(frame.state(), isolated, collector, camera);
            if (frame.reel() != null) frame.reel().submit(poses, collector);
            return true;
        } catch (LinkageError | RuntimeException error) {
            disable(error);
            return false;
        }
    }

    private void disable(Throwable error) {
        failed = true;
        DISPLAYS.clear();
        SmartNpc.LOGGER.warn("Smart NPC could not render with Punchy Moves. Falling back to the existing NPC renderer.", error);
    }
}
