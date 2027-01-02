package com.pla.smart_npc.client.compat;

import com.mojang.authlib.GameProfile;
import com.pla.smart_npc.client.renderer.FakePlayerTextureUtils;
import com.pla.smart_npc.entity.FishingRodCastState;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PunchyNpcEmote;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** A stable client-side player for player renderers. Never ticked or added to the world or tab list. */
public class NpcDisplayPlayer extends RemotePlayer implements FishingRodCastState {
    private int lastTick = -1;
    private byte punchyEmote;
    private String pendingPunchyEmote;
    private InteractionHand castHand;
    private GameProfile skinProfile;
    private ResourceLocation skin;
    private String skinModel = "default";
    private ResourceLocation cape;
    private boolean inWater;
    private boolean underWater;
    private boolean inLava;
    private boolean climbing;
    private Optional<BlockPos> climbablePos = Optional.empty();
    private float swimAmount;
    private ReelingFishingHook reelingHook;

    public boolean hasPunchyEmote() {
        return this.punchyEmote != 0;
    }

    @Nullable
    public String takePunchyEmote() {
        String clip = this.pendingPunchyEmote;
        this.pendingPunchyEmote = null;
        return clip;
    }

    protected NpcDisplayPlayer(PlayerNpcEntity npc) {
        super((ClientLevel) npc.level(), new GameProfile(npc.getUUID(), npc.getName().getString()));
    }

    public void copyFrom(PlayerNpcEntity npc) {
        copyFrom(npc, null);
    }

    void copyFrom(PlayerNpcEntity npc, @Nullable ItemStack reelingRod) {
        setPos(npc.getX(), npc.getY(), npc.getZ());
        xo = npc.xo;
        yo = npc.yo;
        zo = npc.zo;
        xOld = npc.xOld;
        yOld = npc.yOld;
        zOld = npc.zOld;
        xCloak = npc.xCloak;
        yCloak = npc.yCloak;
        zCloak = npc.zCloak;
        xCloakO = npc.xCloakO;
        yCloakO = npc.yCloakO;
        zCloakO = npc.zCloakO;
        setYRot(npc.getYRot());
        setXRot(npc.getXRot());
        yRotO = npc.yRotO;
        xRotO = npc.xRotO;
        yBodyRot = npc.yBodyRot;
        yBodyRotO = npc.yBodyRotO;
        yHeadRot = npc.yHeadRot;
        yHeadRotO = npc.yHeadRotO;
        tickCount = npc.tickCount;
        hurtTime = npc.hurtTime;
        hurtDuration = npc.hurtDuration;
        deathTime = npc.deathTime;
        attackAnim = npc.attackAnim;
        oAttackAnim = npc.oAttackAnim;
        swinging = npc.swinging;
        swingTime = npc.swingTime;
        swingingArm = npc.swingingArm;
        // Skin file edits can finish while the Options screen has the world paused.
        skin = FakePlayerTextureUtils.getPlayerSkin(npc);
        skinModel = FakePlayerTextureUtils.getPlayerSkinType(npc) == FakePlayerTextureUtils.SkinType.SLIM ? "slim" : "default";
        if (lastTick != tickCount) {
            deltaMovementOnPreviousTick = getDeltaMovement();
        }
        setDeltaMovement(npc.getDeltaMovement());
        setOnGround(npc.onGround());
        setPose(npc.getPose());
        setShiftKeyDown(npc.isShiftKeyDown());
        setSprinting(npc.isSprinting());
        byte emote = npc.getPunchyEmote();
        if (emote != this.punchyEmote) {
            this.punchyEmote = emote;
            PunchyNpcEmote requested = PunchyNpcEmote.fromId(emote);
            this.pendingPunchyEmote = requested == null ? null : requested.clip();
        }
        setSwimming(npc.isSwimming());
        setInvisible(npc.isInvisible());
        setMainArm(npc.getMainArm());
        inWater = npc.isInWater();
        underWater = npc.isUnderWater();
        inLava = npc.isInLava();
        climbing = npc.onClimbable();
        swimAmount = npc.getSwimAmount(1.0F);
        setSharedFlag(7, npc.isFallFlying());
        fallFlyTicks = npc.getFallFlyingTicks();
        setSharedFlag(0, npc.isOnFire());
        setRemainingFireTicks(npc.getRemainingFireTicks());
        fallDistance = npc.fallDistance;
        setAirSupply(npc.getAirSupply());
        setTicksFrozen(npc.getTicksFrozen());
        setIsInPowderSnow(npc.isInPowderSnow);
        setArrowCount(npc.getArrowCount());
        setStingerCount(npc.getStingerCount());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(npc.getMaxHealth());
        setHealth(npc.getHealth());
        castHand = reelingRod != null ? null
                : npc.isFishingRodCast(InteractionHand.MAIN_HAND) ? InteractionHand.MAIN_HAND
                : npc.isFishingRodCast(InteractionHand.OFF_HAND) ? InteractionHand.OFF_HAND : null;
        ItemStack mainHand = reelingRod != null ? reelingRod : npc.getMainHandItem();
        if (!ItemStack.matches(getMainHandItem(), mainHand)) {
            setItemSlot(EquipmentSlot.MAINHAND, mainHand.copy());
        }

        if (lastTick != tickCount) {
            lastTick = tickCount;
            walkAnimation.update(npc.walkAnimation.speed(), 1.0F);
            skinProfile = npc.getProfile();
            cape = FakePlayerTextureUtils.getPlayerCape(npc).orElse(null);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot == EquipmentSlot.MAINHAND) continue;
                ItemStack stack = npc.getItemBySlot(slot);
                if (!ItemStack.matches(getItemBySlot(slot), stack)) {
                    setItemSlot(slot, stack.copy());
                }
            }
            // startUsingItem only sets the hand/use flags on the server. This player receives no packets.
            entityData.set(DATA_LIVING_ENTITY_FLAGS, npc.getEntityData().get(DATA_LIVING_ENTITY_FLAGS));
            useItem = npc.isUsingItem() ? getItemInHand(npc.getUsedItemHand()) : ItemStack.EMPTY;
            useItemRemaining = npc.getUseItemRemainingTicks();
        }
    }

    ReelingFishingHook reelingHook(Vec3 position, float progress) {
        if (reelingHook == null) {
            FishingHook activeHook = fishing;
            reelingHook = new ReelingFishingHook(this);
            fishing = activeHook; // FishingHook.setOwner temporarily replaces Player.fishing.
        }
        reelingHook.progress = progress;
        reelingHook.setPos(position);
        reelingHook.xo = position.x;
        reelingHook.yo = position.y;
        reelingHook.zo = position.z;
        return reelingHook;
    }

    /** A visual line source kept separate from Player.fishing so the player animator can enter its reel phase. */
    public static final class ReelingFishingHook extends FishingHook {
        private float progress;

        private ReelingFishingHook(NpcDisplayPlayer player) {
            super(EntityType.FISHING_BOBBER, player.level());
            setOwner(player);
        }

        public float progress() {
            return progress;
        }
    }

    @Override
    public boolean isFishingRodCast(InteractionHand hand) {
        return castHand == hand;
    }

    @Override
    public boolean isSpectator() {
        // The NPC's tab-list entry is a spectator, its body and equipment are visible.
        return false;
    }

    @Override
    public boolean isModelPartShown(PlayerModelPart part) {
        return true;
    }

    @Override
    public GameProfile getGameProfile() {
        // YSM resolves base model skins through the profile.
        return skinProfile != null && skinProfile.isComplete() ? skinProfile : super.getGameProfile();
    }

    @Override
    public @NotNull String getModelName() {
        return skinModel;
    }

    @Override
    public boolean isInWater() {
        return inWater;
    }

    @Override
    public boolean isUnderWater() {
        return underWater;
    }

    @Override
    public boolean isInLava() {
        return inLava;
    }

    @Override
    public boolean onClimbable() {
        return climbing;
    }

    void copyClimbingPose(PlayerNpcEntity npc) {
        climbablePos = climbing ? npc.getLastClimbablePos() : Optional.empty();
        if (climbablePos.isEmpty()) return;
        var surface = level().getBlockState(climbablePos.get());
        if (surface.getBlock() instanceof LadderBlock || surface.getBlock() instanceof TrapDoorBlock) {
            float yaw = surface.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite().toYRot();
            setYRot(yaw);
            yRotO = yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
        }
    }

    @Override
    public Optional<BlockPos> getLastClimbablePos() {
        return climbablePos;
    }

    @Override
    public float getSwimAmount(float partialTick) {
        return swimAmount;
    }

    @Override
    public @NotNull ResourceLocation getSkinTextureLocation() {
        return skin == null ? super.getSkinTextureLocation() : skin;
    }

    @Override
    public boolean isCapeLoaded() {
        return cape != null;
    }

    @Override
    public @Nullable ResourceLocation getCloakTextureLocation() {
        return cape;
    }
}
