package com.pla.smart_npc.client.compat;

import com.mojang.authlib.GameProfile;
import com.pla.smart_npc.client.renderer.FakePlayerTextureUtils;
import com.pla.smart_npc.entity.FishingRodCastState;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PunchyNpcEmote;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/** A stable client-side player for player renderers. Never ticked or added to the world or tab list. */
public final class NpcDisplayPlayer extends RemotePlayer implements FishingRodCastState {
    private static final AtomicInteger NEXT_DISPLAY_ID = new AtomicInteger(-1);
    private int lastTick = -1;
    private FishingHook reelingHook;
    private byte punchyEmote;
    private String pendingPunchyEmote;
    private InteractionHand castHand;
    private GameProfile skinProfile;
    private PlayerSkin skin;
    private boolean inWater;
    private boolean underWater;
    private boolean inLava;
    private boolean climbing;
    private Optional<BlockPos> climbablePos = Optional.empty();
    private float swimAmount;
    private @Nullable SwingDescription currentSwing;
    private boolean swinging;
    private float previousSwingAnimation;
    private float swingAnimation;

    public boolean hasPunchyEmote() {
        return this.punchyEmote != 0;
    }

    @Nullable
    public String takePunchyEmote() {
        String clip = this.pendingPunchyEmote;
        this.pendingPunchyEmote = null;
        return clip;
    }

    public NpcDisplayPlayer(PlayerNpcEntity npc) {
        super((ClientLevel) npc.level(), new GameProfile(npc.getUUID(), npc.getName().getString()));
        setId(nextDisplayId());
    }

    // Client levels leave the ID unassigned, while the renderer needs a stable ID for item models.
    static int nextDisplayId() {
        return NEXT_DISPLAY_ID.getAndDecrement();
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
        currentSwing = npc.getCurrentSwing();
        swinging = npc.isSwinging();
        previousSwingAnimation = npc.getSwingAnimation(0.0F);
        swingAnimation = npc.getSwingAnimation(1.0F);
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
        climbablePos = climbing ? npc.getLastClimbablePos() : Optional.empty();
        if (climbablePos.isPresent()) {
            var surface = level().getBlockState(climbablePos.get());
            if (surface.getBlock() instanceof LadderBlock || surface.getBlock() instanceof TrapDoorBlock) {
                // Both blocks face away from their support. The animated avatar faces the rungs.
                float yaw = surface.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite().toYRot();
                setYRot(yaw);
                yRotO = yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = yaw;
            }
        }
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
            walkAnimation.update(npc.walkAnimation.speed(), 1.0F, 1.0F);
            skinProfile = npc.getProfile();
            skin = FakePlayerTextureUtils.getPlayerSkinData(npc);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot == EquipmentSlot.BODY || slot == EquipmentSlot.MAINHAND) continue;
                ItemStack stack = npc.getItemBySlot(slot);
                if (!ItemStack.matches(getItemBySlot(slot), stack)) {
                    setItemSlot(slot, stack.copy());
                }
            }
            // startUsingItem only sets the hand/use flags on the server. This player receives no packets.
            boolean using = npc.isUsingItem();
            setLivingEntityFlag(2, using && npc.getUsedItemHand() == InteractionHand.OFF_HAND);
            setLivingEntityFlag(1, using);
            useItem = using ? getItemInHand(npc.getUsedItemHand()) : ItemStack.EMPTY;
            useItemRemaining = using ? npc.getUseItemRemainingTicks() : 0;
        }
    }

    FishingHook reelingHook(Vec3 position) {
        if (reelingHook == null) {
            FishingHook activeHook = fishing;
            reelingHook = new FishingHook(EntityTypes.FISHING_BOBBER, level());
            reelingHook.setId(nextDisplayId());
            reelingHook.setOwner(this);
            fishing = activeHook; // FishingHook.setOwner temporarily replaces Player.fishing.
        }
        reelingHook.setPos(position);
        reelingHook.xo = position.x;
        reelingHook.yo = position.y;
        reelingHook.zo = position.z;
        reelingHook.xOld = position.x;
        reelingHook.yOld = position.y;
        reelingHook.zOld = position.z;
        return reelingHook;
    }

    @Override
    public boolean isFishingRodCast(InteractionHand hand) {
        return castHand == hand;
    }

    @Override
    public @Nullable SwingDescription getCurrentSwing() {
        return currentSwing;
    }

    @Override
    public boolean isSwinging() {
        return swinging;
    }

    @Override
    public float getSwingAnimation(float partialTick) {
        return Mth.lerp(partialTick, previousSwingAnimation, swingAnimation);
    }

    @Override
    public GameType gameMode() {
        // The NPC's tab-list entry is a spectator, its body and equipment are visible.
        return GameType.SURVIVAL;
    }

    @Override
    public boolean isModelPartShown(PlayerModelPart part) {
        return true;
    }

    @Override
    public GameProfile getGameProfile() {
        return skinProfile != null ? skinProfile : super.getGameProfile();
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

    @Override
    public Optional<BlockPos> getLastClimbablePos() {
        return climbablePos;
    }

    @Override
    public float getSwimAmount(float partialTick) {
        return swimAmount;
    }

    @Override
    public @NotNull PlayerSkin getSkin() {
        return skin == null ? super.getSkin() : skin;
    }
}
