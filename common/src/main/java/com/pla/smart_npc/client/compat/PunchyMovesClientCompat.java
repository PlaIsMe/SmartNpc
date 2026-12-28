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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Uses the player renderer hooks installed by Punchy Moves and Expressions, with no dependency on their internals. */
public final class PunchyMovesClientCompat {
    public record Frame(AvatarRenderer<AbstractClientPlayer> renderer, AvatarRenderState state, Vec3 offset) {}

    private static final boolean INSTALLED = Platform.isModLoaded("punchy_moves");
    private static final Map<PlayerNpcEntity, NpcDisplayPlayer> DISPLAYS = new WeakHashMap<>();
    private boolean failed;

    public static void onLogout() {
        DISPLAYS.clear();
    }

    public @Nullable Frame extract(PlayerNpcEntity npc, FakePlayerRenderState npcState, Vec3 npcOffset) {
        if (!INSTALLED || failed || !SmartNpcCompatConfig.PUNCHY_MOVES_ENABLED.get()
                || BetterCombatClientCompat.hasActiveAttackAnimation(npc)) {
            return null;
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
            var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
            var state = renderer.createRenderState(player, npcState.partialTick);
            state.nameTag = null;
            state.scoreText = null;
            state.capeFlap = npcState.capeFlap;
            state.capeLean = npcState.capeLean;
            state.capeLean2 = npcState.capeLean2;
            // The dispatcher applies the NPC renderer's offset when it submits this frame.
            return new Frame(renderer, state, renderer.getRenderOffset(state).subtract(npcOffset));
        } catch (LinkageError | RuntimeException error) {
            disable(error);
            return null;
        }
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
