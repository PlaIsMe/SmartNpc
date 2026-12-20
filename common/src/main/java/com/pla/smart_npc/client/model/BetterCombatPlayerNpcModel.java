package com.pla.smart_npc.client.model;

import com.pla.smart_npc.client.renderer.FakePlayerRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import com.pla.smart_npc.client.compat.BetterCombatClientCompat;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * PlayerModel variant used by the fake-player renderer so optional Better
 * Combat attack keyframes can be applied after vanilla pose calculation.
 */
public class BetterCombatPlayerNpcModel extends PlayerModel {
    public BetterCombatPlayerNpcModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(PlayerRenderState state) {
        super.setupAnim(state);
        if (!(state instanceof FakePlayerRenderState npcState)) return;
        this.head.visible = !npcState.hideHead;
        this.hat.visible = state.showHat && !npcState.hideHead;
        PlayerNpcEntity playerNpc = npcState.npc;
        if (playerNpc == null) return;
        float partialTick = npcState.partialTick;
        boolean betterCombatApplied = BetterCombatClientCompat.applyAttackAnimation(this, playerNpc, partialTick);
        if (!betterCombatApplied) {
            betterCombatApplied = BetterCombatClientCompat.applyPoseAnimation(this, playerNpc, partialTick);
        }
        if (!betterCombatApplied) {
            return;
        }

        // PlayerAnimator normally injects before PlayerModel copies base parts
        // into the skin overlays. We apply at TAIL, so repeat those copies here.
        this.hat.copyFrom(this.head);
        this.jacket.copyFrom(this.body);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftPants.copyFrom(this.leftLeg);
        this.rightPants.copyFrom(this.rightLeg);
    }
}
