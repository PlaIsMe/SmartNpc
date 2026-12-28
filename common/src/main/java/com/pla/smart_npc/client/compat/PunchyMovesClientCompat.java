package com.pla.smart_npc.client.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.renderer.FakePlayerRenderState;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.mixin.FishingHookAccessor;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Uses the player renderer hooks installed by Punchy Moves and Expressions, with no dependency on their internals. */
public final class PunchyMovesClientCompat {
    private static final boolean INSTALLED = Platform.isModLoaded("punchy_moves");
    private static final Map<PlayerNpcEntity, NpcDisplayPlayer> DISPLAYS = new WeakHashMap<>();
    private boolean failed;
    private boolean fishingLineFailed;

    public static void onLogout() {
        DISPLAYS.clear();
    }

    public boolean submit(PlayerNpcEntity npc, FakePlayerRenderState npcState, Vec3 npcOffset, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!isEnabledFor(npc)) {
            return false;
        }
        try {
            NpcDisplayPlayer player = syncDisplay(npc, npc.getClientFishingBobber());
            // Expressions registers its face layer on the dispatcher's live renderers at resource reload.
            var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
            var state = renderer.createRenderState(player, npcState.partialTick);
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
            PoseStack isolated = new PoseStack();
            isolated.last().pose().set(poses.last().pose());
            isolated.last().normal().set(poses.last().normal());
            // The dispatcher already handled the NPC. Run the player's own offset hook exactly once.
            Vec3 offset = renderer.getRenderOffset(state).subtract(npcOffset);
            isolated.translate(offset.x, offset.y, offset.z);
            renderer.submit(state, isolated, collector, camera);
            return true;
        } catch (LinkageError | RuntimeException error) {
            failed = true;
            DISPLAYS.clear();
            SmartNpc.LOGGER.warn("Smart NPC could not render with Punchy Moves. Falling back to the normal NPC renderer.", error);
            return false;
        }
    }

    public @Nullable Vec3 getFishingLineOffset(PlayerNpcEntity npc, PlayerNpcFishingBobberEntity bobber, float partialTick) {
        InteractionHand hand = bobber.getCastHand();
        boolean mainHandRod = npc.getMainHandItem().getItem() instanceof FishingRodItem;
        if (fishingLineFailed || !isEnabledFor(npc) || !npc.isFishingRodCast(hand)
                || mainHandRod != (hand == InteractionHand.MAIN_HAND)) {
            return null;
        }
        try {
            FishingHook hook = syncDisplay(npc, bobber).fishing;
            if (hook == null || !(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(hook) instanceof FishingHookRenderer renderer)) {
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

    private static NpcDisplayPlayer syncDisplay(PlayerNpcEntity npc, @Nullable PlayerNpcFishingBobberEntity bobber) {
        NpcDisplayPlayer player = DISPLAYS.computeIfAbsent(npc, NpcDisplayPlayer::new);
        player.copyFrom(npc);
        player.copyClimbingPose(npc);
        if (!player.isFishingRodCast(InteractionHand.MAIN_HAND) && !player.isFishingRodCast(InteractionHand.OFF_HAND)) {
            player.fishing = null;
            return player;
        }
        // The player renderer uses this untracked hook as animation input. The NPC bobber remains visible.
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
            hook.xOld = bobber.xOld;
            hook.yOld = bobber.yOld;
            hook.zOld = bobber.zOld;
        }
        return player;
    }
}
