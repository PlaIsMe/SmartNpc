package com.pla.smart_npc.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pla.smart_npc.clazz.FakePlayer;
import com.pla.smart_npc.client.compat.BetterCombatClientCompat;
import com.pla.smart_npc.client.compat.PunchyMovesClientCompat;
import com.pla.smart_npc.client.gui.SmartNpcInspectorOverlay;
import com.pla.smart_npc.client.model.BetterCombatPlayerNpcModel;
import com.pla.smart_npc.client.renderer.layer.BetterCombatItemInHandLayer;
import com.pla.smart_npc.compat.BetterCombatCompat;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PlayerNpcFishingBobberEntity;
import com.pla.smart_npc.platform.NpcPlatform;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ArrowLayer;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class FakePlayerRenderer<T extends FakePlayer> extends MobRenderer<T, PlayerRenderState, PlayerModel> {
    private final PlayerModel defaultModel;
    private final PlayerModel slimModel;
    private final RenderLayer<PlayerRenderState, PlayerModel> defaultArmorLayer;
    private final RenderLayer<PlayerRenderState, PlayerModel> slimArmorLayer;
    private final PunchyMovesClientCompat punchyMoves = new PunchyMovesClientCompat();

    public FakePlayerRenderer(EntityRendererProvider.Context context) {
        super(context, new BetterCombatPlayerNpcModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.defaultModel = this.model;
        this.slimModel = new BetterCombatPlayerNpcModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.defaultArmorLayer = new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getEquipmentRenderer());
        this.slimArmorLayer = new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR)), context.getEquipmentRenderer());
        addLayer(this.defaultArmorLayer);
        addLayer(new CustomHeadLayer<>(this, context.getModelSet()));
        addLayer(new WingsLayer<>(this, context.getModelSet(), context.getEquipmentRenderer()));
        addLayer(BetterCombatCompat.isLoaded() ? new BetterCombatItemInHandLayer(this) : new ItemInHandLayer<>(this));
        addLayer(new ArrowLayer<>(this, context));
        addLayer(new CapeLayer(this, context.getModelSet(), context.getEquipmentAssets()));
    }

    @Nullable Vec3 getAnimatedFishingLineOffset(PlayerNpcEntity npc, PlayerNpcFishingBobberEntity bobber, float partialTick) {
        if (SmartNpcInspectorOverlay.shouldRenderInspectatorCameraTargetBody(npc)) return null;
        return this.punchyMoves.getFishingLineOffset(npc, bobber, partialTick);
    }

    @Override
    public PlayerRenderState createRenderState() {
        return new FakePlayerRenderState();
    }

    @Override
    public void render(PlayerRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light) {
        FakePlayerRenderState npcState = (FakePlayerRenderState) state;
        if (npcState.npc != null && !npcState.hideHead
                && this.punchyMoves.render(npcState.npc, npcState, getRenderOffset(state), poseStack, buffers, light)) {
            if (state.nameTag != null) {
                this.renderNameTag(state, state.nameTag, poseStack, buffers, light);
            }
            return;
        }
        boolean slim = state.skin.model() == PlayerSkin.Model.SLIM;
        this.model = slim ? slimModel : defaultModel;
        this.layers.set(0, slim ? slimArmorLayer : defaultArmorLayer);
        super.render(state, poseStack, buffers, light);
    }

    @Override
    public void extractRenderState(T entity, PlayerRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTick, this.itemModelResolver);
        FakePlayerRenderState npcState = (FakePlayerRenderState) state;
        npcState.npc = entity instanceof PlayerNpcEntity npc ? npc : null;
        npcState.partialTick = partialTick;
        npcState.hideHead = SmartNpcInspectorOverlay.shouldRenderInspectatorCameraTargetBody(entity);
        state.skin = FakePlayerTextureUtils.getRenderSkin(entity);
        state.showHat = state.showJacket = state.showLeftPants = state.showRightPants = true;
        state.showLeftSleeve = state.showRightSleeve = state.showCape = true;
        state.arrowCount = entity.getArrowCount();
        state.isCrouching = entity.isShiftKeyDown() || entity.isCrouching();
        state.fallFlyingTimeInTicks = entity.getFallFlyingTicks() + partialTick;
        state.leftArmPose = getArmPose(entity, HumanoidArm.LEFT);
        state.rightArmPose = getArmPose(entity, HumanoidArm.RIGHT);
        if (entity.isUsingItem() && NpcPlatform.canPerformAction(entity.getUseItem(), "SHIELD_BLOCK")
                || npcState.npc != null && (npcState.npc.isSocialNoticePausingWork()
                || npcState.npc.isHealing() || BetterCombatClientCompat.hasActiveAttackAnimation(npcState.npc))) {
            state.attackTime = 0;
        }
        extractCape(entity, state, partialTick);
    }

    private static void extractCape(FakePlayer entity, PlayerRenderState state, float partialTick) {
        double x = Mth.lerp(partialTick, entity.xCloakO, entity.xCloak) - Mth.lerp(partialTick, entity.xo, entity.getX());
        double y = Mth.lerp(partialTick, entity.yCloakO, entity.yCloak) - Mth.lerp(partialTick, entity.yo, entity.getY());
        double z = Mth.lerp(partialTick, entity.zCloakO, entity.zCloak) - Mth.lerp(partialTick, entity.zo, entity.getZ());
        float bodyRot = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(bodyRot);
        double cos = -Mth.cos(bodyRot);
        state.capeFlap = Mth.clamp((float) y * 10, -6, 32);
        state.capeLean = Mth.clamp((float) (x * sin + z * cos) * 100 * (1 - state.fallFlyingScale()), 0, 150);
        state.capeLean2 = Mth.clamp((float) (x * cos - z * sin) * 100, -20, 20);
        if (state.isCrouching) state.capeFlap += 25;
    }

    private HumanoidModel.ArmPose getArmPose(T entity, HumanoidArm arm) {
        InteractionHand hand = arm == entity.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = entity.getItemInHand(hand);
        if (stack.isEmpty()) return HumanoidModel.ArmPose.EMPTY;
        boolean using = entity.isUsingItem() && entity.getUsedItemHand() == hand;
        if (using && NpcPlatform.canPerformAction(stack, "SHIELD_BLOCK")) return HumanoidModel.ArmPose.BLOCK;
        if (hand != InteractionHand.MAIN_HAND) return HumanoidModel.ArmPose.EMPTY;
        if (using && stack.is(Items.SPYGLASS)) return HumanoidModel.ArmPose.SPYGLASS;
        if (stack.getItem() instanceof CrossbowItem) return using ? HumanoidModel.ArmPose.CROSSBOW_CHARGE : HumanoidModel.ArmPose.CROSSBOW_HOLD;
        if (stack.getItem() instanceof BowItem && entity.isAggressive()) return HumanoidModel.ArmPose.BOW_AND_ARROW;
        if (entity instanceof PlayerNpcEntity npc && npc.getMainHandAttackAnimationTicks() > 0) return HumanoidModel.ArmPose.EMPTY;
        return HumanoidModel.ArmPose.ITEM;
    }

    @Override
    protected boolean shouldShowName(T entity, double distanceToCameraSq) {
        if (entity instanceof PlayerNpcEntity npc && npc.isDisplayNameHiddenBySneakingAi()) return false;
        return SmartNpcInspectorOverlay.shouldForceInspectatorTargetName(entity) || super.shouldShowName(entity, distanceToCameraSq);
    }

    @Override
    protected void setupRotations(PlayerRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.isAutoSpinAttack || state.hasPose(Pose.SLEEPING) || state.deathTime > 0) return;
        if (state.isFallFlying) {
            poseStack.mulPose(Axis.XP.rotationDegrees(state.fallFlyingScale() * (-90 - state.xRot)));
        } else if (state.swimAmount > 0) {
            float swimPitch = state.isInWater ? -90 - state.xRot : -90;
            poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(state.swimAmount, 0, swimPitch)));
            if (state.isVisuallySwimming) poseStack.translate(0, -1, 0.3);
        }
    }

    @Override
    protected void scale(PlayerRenderState state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    @Override
    public ResourceLocation getTextureLocation(PlayerRenderState state) {
        return state.skin.texture();
    }
}
