package com.pla.smart_npc.client.renderer.layer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pla.smart_npc.client.renderer.FakePlayerRenderState;
import com.pla.smart_npc.client.compat.BetterCombatClientCompat;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Vanilla ItemInHandLayer with PlayerAnimator's held-item transform hook added
 * for PlayerNpcEntity.
 *
 * Better Combat attack animations and weapon idle poses contain rightItem/leftItem
 * channels in addition to rightArm/leftArm. PlayerAnimator normally injects these item
 * channels into ItemInHandLayer only when the entity implements its animated
 * Player interface. PlayerNpcEntity is a PathfinderMob, so that injection does
 * not run for it and the weapon keeps the vanilla grip/rotation.
 */
public final class BetterCombatItemInHandLayer extends ItemInHandLayer<PlayerRenderState, PlayerModel> {
    public BetterCombatItemInHandLayer(RenderLayerParent<PlayerRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    protected void renderArmWithItem(PlayerRenderState state, ItemStackRenderState itemStack, HumanoidArm arm, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (itemStack.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        this.getParentModel().translateToHand(arm, poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));

        boolean leftHand = arm == HumanoidArm.LEFT;
        poseStack.translate((leftHand ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);

        // PlayerAnimator's HeldItemMixin applies attack/pose rightItem/leftItem here,
        // immediately before ItemStackRenderState#render. Keeping the same
        // transform order is important because the animation was authored in
        // this post-vanilla-item-transform coordinate space.
        if (state instanceof FakePlayerRenderState npcState && npcState.npc != null) {
            BetterCombatClientCompat.applyHeldItemTransform(poseStack, npcState.npc, arm, npcState.partialTick);
        }
        itemStack.render(poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
