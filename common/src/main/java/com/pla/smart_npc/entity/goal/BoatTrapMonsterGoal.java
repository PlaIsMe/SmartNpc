package com.pla.smart_npc.entity.goal;

import com.pla.smart_npc.util.PlayerNpcBlockSoundUtil;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.util.InventoryUtils;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.EnumSet;

public class BoatTrapMonsterGoal extends Goal {
    private static final double MAX_TRAP_DISTANCE_SQR = 5.5D * 5.5D;
    private static final int COOLDOWN_TICKS = 20 * 22;

    private final PlayerNpcEntity playerNpc;
    private LivingEntity target;

    public BoatTrapMonsterGoal(PlayerNpcEntity playerNpc) {
        this.playerNpc = playerNpc;
        this.setFlags(EnumSet.of(Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!(this.playerNpc.level() instanceof ServerLevel)
                || !this.playerNpc.isAlive()
                || this.playerNpc.isNoAi()
                || this.playerNpc.isPassenger()
                || this.playerNpc.isHealing()
                || this.playerNpc.getBoatTrapCooldown() > 0
                || !InventoryUtils.hasItem(this.playerNpc, stack -> stack.getItem() instanceof BoatItem)) {
            return false;
        }

        LivingEntity currentTarget = this.playerNpc.getTarget();
        if (!this.isValidTrapTarget(currentTarget)
                || currentTarget.isPassenger()
                || this.playerNpc.distanceToSqr(currentTarget) > MAX_TRAP_DISTANCE_SQR) {
            return false;
        }

        this.target = currentTarget;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }

    @Override
    public void start() {
        LivingEntity passenger = this.target;
        this.target = null;
        if (!(this.playerNpc.level() instanceof ServerLevel serverLevel) || !this.isValidTrapTarget(passenger)
                || passenger.isPassenger() || this.playerNpc.distanceToSqr(passenger) > MAX_TRAP_DISTANCE_SQR) {
            return;
        }

        Boat boat = net.minecraft.world.entity.EntityTypes.OAK_BOAT.create(serverLevel, EntitySpawnReason.TRIGGERED);
        if (boat == null) return;
        boat.snapTo(passenger.getX(), passenger.getY(), passenger.getZ(), passenger.getYRot(), 0.0F);
        AABB bounds = boat.getBoundingBox();
        // The trap spawns around its intended passenger. Other collisions still prevent placement.
        if (!serverLevel.noBlockCollision(boat, bounds) || !serverLevel.noBorderCollision(boat, bounds)
                || !serverLevel.getEntities(boat, bounds, entity -> entity != passenger && boat.canCollideWith(entity)).isEmpty()) {
            return;
        }

        ItemStack boatStack = this.playerNpc.consumeInventoryItem(stack -> stack.getItem() instanceof BoatItem, 1).orElse(ItemStack.EMPTY);
        if (boatStack.isEmpty()) return;

        if (!serverLevel.addFreshEntity(boat) || !passenger.startRiding(boat)) {
            boat.discard();
            if (!InventoryUtils.addItem(this.playerNpc, boatStack)) {
                this.playerNpc.spawnAtLocation(boatStack);
            }
            return;
        }

        this.playerNpc.getLookControl().setLookAt(passenger, 40.0F, 40.0F);
        this.playerNpc.swing(InteractionHand.MAIN_HAND, this.playerNpc.getItemInHand(InteractionHand.MAIN_HAND).getInteractAnimation(), true);
        this.playerNpc.setCurrentAiState("ai.player_npc.trapping_monster_boat");
        this.playerNpc.setCurrentAiDetail(passenger.getDisplayName().getString());
        PlayerNpcBlockSoundUtil.playPlaceCue(serverLevel, passenger.blockPosition(), BlockSoundSets.WOOD, SoundSource.HOSTILE, 0.8F, 1.0F);
        this.playerNpc.setBoatTrapCooldown(COOLDOWN_TICKS + this.playerNpc.getRandom().nextInt(20 * 25));
        this.playerNpc.setCurrentAiState(PlayerNpcEntity.AI_IDLE);
    }

    private boolean isValidTrapTarget(LivingEntity target) {
        return target instanceof Monster
                && !(target instanceof PlayerNpcEntity)
                && !(target instanceof Player)
                && target.isAlive();
    }
}
