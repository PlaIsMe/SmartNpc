package com.pla.smart_npc.entity.goal;

import com.pla.smart_npc.clazz.PlayerNpcInterest;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.ai.ElytraFlightAi;
import com.pla.smart_npc.entity.ai.InventoryEquipmentSwap;
import com.pla.smart_npc.entity.ai.MaceCombatAi;
import com.pla.smart_npc.entity.ai.SpearCombatAi;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import com.pla.smart_npc.util.SmartNpcItemUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** One owner for the launch, armor changes, smash and any Wind Burst follow-ups. */
public final class MaceCombatGoal extends Goal {
    private static final double MAX_AIR_SPEED = 0.44;
    private static final double AIR_ACCELERATION = 0.075;
    private static final int REDEPLOY_TICKS = 5;
    // A rocket rebound takes about 70 ticks from armor swap to the next hit.
    // Leave room for steering so the combat deadline cannot cut a normal dive short.
    private static final int ROCKET_CHAIN_TICKS = 90;
    private static final int DIVE_ROCKET_HOLD_TICKS = 3;
    private static final int POWERED_DESCENT_LIMIT = 26;

    private enum Phase { READY, THROW, LAUNCH, WINGS, JUMP, BOOST, DIVE_BOOST, POWERED_DESCENT, ARMOR, DIVE, LAND }

    private final PlayerNpcEntity npc;
    private LivingEntity target;
    private InventoryEquipmentSwap hand;
    private InventoryEquipmentSwap spear;
    private Phase phase;
    private int phaseTick;
    private int deadline;
    private int nextAttempt;
    private int nextThrow;
    private double climbY;
    private Vec3 lastPosition;
    private Vec3 targetVelocity;
    private boolean suppressRescue;
    private boolean advanced;
    private boolean rocketDescent;
    private boolean spearForDive;
    private int spearWindupTicks;

    public MaceCombatGoal(PlayerNpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    public boolean active() {
        return phase != null;
    }

    public boolean usingPrimarySpear(ItemStack stack) {
        return hand != null && hand.displaced(stack);
    }

    public boolean ownsFall() {
        if (npc.onGround() || npc.isInWater() || npc.isInLava() || npc.onClimbable()) suppressRescue = false;
        return active() || suppressRescue;
    }

    private boolean eligible(LivingEntity enemy) {
        return npc.getElytraFlight().validEnemy(enemy) && npc.isAlive() && !npc.isNoAi() && !npc.isPassenger()
                && !npc.isHealing() && !npc.isSleeping() && !npc.isOnFire()
                && (!npc.isUsingItem() || !active() && SpearCombatAi.using(npc, InteractionHand.MAIN_HAND)
                    || spear != null && SpearCombatAi.using(npc, InteractionHand.OFF_HAND))
                && !npc.isInWater() && !npc.isInLava() && !npc.hasEffect(MobEffects.LEVITATION)
                && !npc.hasEffect(MobEffects.SLOW_FALLING) && !npc.hasInterest(PlayerNpcInterest.CAUTIOUS)
                && !npc.getElytraFlight().active() && !npc.isClearingCombatObstruction()
                && npc.getHealth() > npc.getMaxHealth() * npc.getSmartNpcFleeHealthRatio(enemy, 0.4F);
    }

    @Override
    public boolean canUse() {
        LivingEntity enemy = npc.getTarget();
        if (enemy == null || npc.tickCount < nextAttempt || !npc.onGround() || npc.isFallFlying()
                || !(npc.level() instanceof ServerLevel level) || npc.distanceToSqr(enemy) > 64) return false;
        nextAttempt = npc.tickCount + 10;
        if (!hasMace() || !eligible(enemy) || npc.getRandom().nextInt(3) != 0) return false;
        boolean rocketLaunch = canLaunchWithRocket();
        if (!rocketLaunch && !npc.hasInventoryItem(Items.WIND_CHARGE)) return false;
        // A charge buys only one short arc. Keep chasing a runner on foot until close
        // enough to cover the ground they gain while we aim down and wait for impact.
        if (npc.distanceToSqr(enemy) > 3.5 * 3.5 && !rocketLaunch) {
            Vec3 separation = enemy.position().subtract(npc.position());
            if (separation.horizontalDistance() > 7 || separation.dot(enemy.getDeltaMovement().multiply(1, 0, 1)) > 0.1) return false;
        }
        return openArena(level, enemy);
    }

    private boolean openArena(ServerLevel level, LivingEntity enemy) {
        return npc.hasLineOfSight(enemy) && openColumn(level, npc) && openColumn(level, enemy);
    }

    private boolean openColumn(ServerLevel level, LivingEntity entity) {
        return level.hasChunkAt(entity.blockPosition()) && level.canSeeSky(entity.blockPosition().above())
                && npc.getElytraFlight().clearBox(level, entity.getBoundingBox().deflate(0.001).expandTowards(0, 10, 0));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return active() && npc.tickCount < deadline && npc.getTarget() == target && eligible(target)
                && npc.distanceToSqr(target) <= 64 * 64;
    }

    @Override
    public void start() {
        target = npc.getTarget();
        if (target == null) return;
        lastPosition = target.position();
        targetVelocity = Vec3.ZERO;
        deadline = npc.tickCount + npc.getRandom().nextIntBetweenInclusive(600, 1200);
        npc.getNavigation().stop();
        npc.getMoveControl().setWantedPosition(npc.getX(), npc.getY(), npc.getZ(), 0);
        npc.setSprinting(false);
        npc.setCurrentAiState("ai.player_npc.mace_attack");
        advanced = false;
        enter(Phase.READY);
    }

    private void enter(Phase next) {
        phase = next;
        phaseTick = 0;
        npc.setCurrentAiDetail(next.name());
    }

    @Override
    public void tick() {
        if (!canContinueToUse()) {
            stop();
            return;
        }
        ServerLevel level = (ServerLevel) npc.level();
        phaseTick++;
        Vec3 step = target.position().subtract(lastPosition).multiply(1, 0, 1);
        lastPosition = target.position();
        // Average real movement across ticks. Ignore teleports and large knockback impulses.
        targetVelocity = step.lengthSqr() > 1 ? Vec3.ZERO : targetVelocity.lerp(step, 0.4);
        Vec3 delta = target.position().subtract(npc.position());
        switch (phase) {
            case READY -> {
                if (!npc.onGround() || !hasMace() || !openArena(level, target) || delta.horizontalDistance() > 8) {
                    stop();
                } else if (canLaunchWithRocket()) {
                    advanced = true;
                    beginClimb(level);
                } else if (!npc.hasInventoryItem(Items.WIND_CHARGE)) {
                    stop();
                } else if (npc.tickCount >= nextThrow) {
                    advanced = false;
                    if (hold(Items.WIND_CHARGE)) enter(Phase.THROW);
                    else stop();
                }
            }
            case THROW -> {
                if (phaseTick >= 3) {
                    if (!openArena(level, target) || !MaceCombatAi.throwCharge(level, npc)) {
                        stop();
                        return;
                    }
                    nextThrow = npc.tickCount + 10;
                    enter(Phase.LAUNCH);
                }
            }
            case LAUNCH -> {
                if (!npc.onGround() && npc.getDeltaMovement().y > 0) {
                    if (hold(Items.MACE)) {
                        chooseOffhandForDive();
                        beginDive();
                    }
                    else stop();
                } else if (phaseTick > 8) stop();
            }
            case WINGS -> {
                if (phaseTick == 1 && !hand.exchangeWithChest(npc)) {
                    stop();
                } else if (phaseTick >= 2) prepareJump();
            }
            case JUMP -> {
                if (!npc.onGround() && npc.getDeltaMovement().y <= 0) {
                    if (npc.getElytraFlight().boostWithRocket(level)) enter(Phase.BOOST);
                    else stop();
                } else if (phaseTick > 35) stop();
            }
            case BOOST -> {
                if (!npc.isFallFlying() || phaseTick > 45 || !clearAhead(level)) {
                    stop();
                } else if (npc.getY() >= climbY || phaseTick >= 8 && npc.getDeltaMovement().y <= 0) {
                    if ((spearForDive || npc.holdsSurvivalTotem()) && delta.y < -6) prepareDescent();
                    else armForDive();
                }
            }
            case DIVE_BOOST -> {
                if (!npc.isFallFlying() || shouldEndPoweredDescent(level, delta)) {
                    armForDive();
                } else if (phaseTick >= DIVE_ROCKET_HOLD_TICKS) {
                    if (npc.getElytraFlight().boostWithRocket(level)) enter(Phase.POWERED_DESCENT);
                    else armForDive();
                }
            }
            case POWERED_DESCENT -> {
                if (!npc.isFallFlying() || phaseTick >= POWERED_DESCENT_LIMIT || shouldEndPoweredDescent(level, delta)) {
                    armForDive();
                }
            }
            case ARMOR -> {
                if (phaseTick == 1) {
                    npc.getElytraFlight().endBoost();
                    if (!hand.exchangeWithChest(npc)) stop();
                } else if (hold(Items.MACE)) beginDive();
                else stop();
            }
            case DIVE -> dive(level, delta);
            case LAND -> {
                if (npc.onGround()) enter(Phase.READY);
            }
        }
    }

    private void chooseOffhandForDive() {
        ItemStack candidate = findOffhandSpear();
        if (candidate.isEmpty() && SpearCombatAi.isSpear(npc.getMainHandItem())) candidate = npc.getMainHandItem();
        var kineticWeapon = candidate.get(DataComponents.KINETIC_WEAPON);
        boolean hasSpear = kineticWeapon != null && !bound(npc.getOffhandItem());
        spearForDive = hasSpear && (!npc.holdsSurvivalTotem() || npc.getRandom().nextBoolean());
        spearWindupTicks = spearForDive ? kineticWeapon.delayTicks() : 0;
    }

    private ItemStack findOffhandSpear() {
        if (SpearCombatAi.isSpear(npc.getOffhandItem())) return npc.getOffhandItem();
        for (int i = 0; i < npc.getInventory().getContainerSize(); i++) {
            ItemStack stack = npc.getInventory().getItem(i);
            if (SpearCombatAi.isSpear(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private void beginDive() {
        enter(Phase.DIVE);
        // A short wind-charge arc needs the wind-up to begin on ascent. A rocket
        // dive starts only after the wings and rocket have been put away.
        if (!spearForDive || bound(npc.getOffhandItem())) return;
        ItemStack candidate = findOffhandSpear();
        if (candidate.isEmpty()) return;
        spear = new InventoryEquipmentSwap(EquipmentSlot.OFFHAND, candidate.getItem());
        if (spear.equip(npc, SpearCombatAi::isSpear)) SpearCombatAi.prime(npc, InteractionHand.OFF_HAND);
        else spear = null;
    }

    public boolean canSmashNow() {
        return phase == Phase.DIVE && npc.getTarget() == target && npc.tickCount < deadline
                && !npc.onGround() && npc.getMainHandItem().is(Items.MACE) && npc.getDeltaMovement().y < 0
                && npc.getY() - target.getY() <= 2.3 && npc.distanceToSqr(target) <= 9 && MaceItem.canSmashAttack(npc);
    }

    public void releaseSpear() {
        if (spear == null) return;
        if (SpearCombatAi.using(npc, InteractionHand.OFF_HAND)) npc.stopUsingItem();
        spear.restore(npc);
        spear = null;
    }

    public boolean ownsOffhand() {
        return spear != null;
    }

    private void prepareDescent() {
        var flight = npc.getElytraFlight();
        flight.stopRocketBoost();
        rocketDescent = true;
        if (flight.prepareRocket()) enter(Phase.DIVE_BOOST);
        else armForDive();
    }

    private boolean shouldEndPoweredDescent(ServerLevel level, Vec3 delta) {
        double descentSpeed = Math.max(0, -npc.getDeltaMovement().y);
        // Allow time for the armor and mace swaps plus the spear's charge before impact.
        double changeoverHeight = 4.5 + 3 * descentSpeed;
        if (spearWindupTicks > 0) {
            int ticksToSmash = spearWindupTicks + 3;
            changeoverHeight = Math.max(changeoverHeight,
                    2.3 + ticksToSmash * (descentSpeed + 0.04 * (ticksToSmash + 1)));
        }
        return -delta.y <= changeoverHeight || !clearAhead(level);
    }

    private void armForDive() {
        if (rocketDescent) npc.getElytraFlight().stopRocketBoost();
        if (holdArmor()) enter(Phase.ARMOR);
        else stop();
    }

    private void dive(ServerLevel level, Vec3 delta) {
        if (npc.onGround() || !npc.getMainHandItem().is(Items.MACE)) {
            stop();
            return;
        }
        Vec3 motion = npc.getDeltaMovement();
        // Steer laterally only. Gravity, charge impulses and fall distance belong to Minecraft.
        Vec3 offset = new Vec3(delta.x, 0, delta.z);
        // Match a runner's velocity at contact instead of slowing down directly behind them.
        Vec3 desired = targetVelocity.add(offset.scale(0.18));
        if (desired.lengthSqr() > MAX_AIR_SPEED * MAX_AIR_SPEED) desired = desired.normalize().scale(MAX_AIR_SPEED);
        Vec3 correction = desired.subtract(motion.x, 0, motion.z);
        npc.setDeltaMovement(motion.add(correction.normalize().scale(Math.min(AIR_ACCELERATION, correction.length()))));
        if (motion.y >= 0) return;

        double height = -delta.y;
        if (canSmashNow()) {
            releaseSpear();
            if (!MaceCombatAi.smash(level, npc, target)) {
                stop();
                return;
            }
            boolean burst = npc.getDeltaMovement().y > 0.1;
            // A real Wind Burst rebound supplies its own launch, even after the last rocket or charge.
            if (!target.isAlive() || npc.getMainHandItem().isEmpty()) {
                stop();
            } else if (burst && advanced && canBoost() && npc.getRandom().nextFloat() < 0.3F) {
                beginClimb(level);
            } else if (!burst) {
                enter(Phase.LAND);
            } else {
                chooseOffhandForDive();
                beginDive();
            }
            return;
        }

        // Allow for both chest swap ticks, ignition and the time a rocket needs to arrest a dive.
        // A runner can leave melee reach during that interval even if the current gap looks small.
        // Wind Burst can launch both fighters. Their relative height then says nothing about
        // the time available for a second smash, so measure the floor in our loaded column.
        double clearance = height;
        if (!target.onGround() && height < 10) {
            Vec3 feet = npc.position();
            var floor = level.clip(new ClipContext(feet, feet.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, npc));
            clearance = feet.y - floor.getLocation().y;
        }
        double ticksLeft = Math.max(0, (Math.sqrt(motion.y * motion.y + 0.16 * Math.max(0, clearance)) + motion.y) / 0.08);
        double horizon = Math.min(8, ticksLeft);
        double projected = offset.add(targetVelocity.scale(horizon)).length();
        boolean outOfReach = projected > 2.7 + ticksLeft * MAX_AIR_SPEED;
        boolean needWings = ticksLeft <= REDEPLOY_TICKS + 1
                && offset.add(targetVelocity.subtract(motion.x, 0, motion.z).scale(horizon)).length() > 2.6;
        if ((outOfReach || needWings) && advanced && canBoost() && openArena(level, target)) {
            beginClimb(level);
        } else if (outOfReach || clearance < 0.3) {
            stop();
        }
    }

    private boolean hasMace() {
        return npc.getMainHandItem().is(Items.MACE) || npc.hasInventoryItem(Items.MACE);
    }

    private static boolean windBurstMace(ItemStack stack) {
        return stack.is(Items.MACE) && !bound(stack)
                && stack.getEnchantments().keySet().stream().anyMatch(enchantment -> enchantment.is(Enchantments.WIND_BURST));
    }

    private boolean canLaunchWithRocket() {
        return (windBurstMace(npc.getMainHandItem()) || npc.hasInventoryItem(MaceCombatGoal::windBurstMace)) && canBoost();
    }

    private boolean canBoost() {
        if (active() && deadline - npc.tickCount < ROCKET_CHAIN_TICKS) return false;
        ItemStack chest = npc.getItemBySlot(EquipmentSlot.CHEST);
        return !bound(chest) && (ElytraFlightAi.usableWings(chest) || npc.hasInventoryItem(s -> ElytraFlightAi.usableWings(s) && !bound(s)))
                && (ElytraFlightAi.safeRocket(npc.getOffhandItem()) || npc.hasInventoryItem(ElytraFlightAi::safeRocket));
    }

    private static boolean bound(ItemStack stack) {
        return EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    private void beginClimb(ServerLevel level) {
        releaseSpear();
        if (!openArena(level, target)) {
            stop();
            return;
        }
        rocketDescent = false;
        chooseOffhandForDive();
        // A spear dive needs room for rocket thrust followed by a charged fall in armor.
        int extraClimb = spearWindupTicks == 0 ? 0 : spearWindupTicks + 6;
        climbY = Math.max(npc.getY() + 5, target.getY() + npc.getRandom().nextIntBetweenInclusive(10, 18) + extraClimb);
        if (ElytraFlightAi.usableWings(npc.getItemBySlot(EquipmentSlot.CHEST))) prepareJump();
        else if (hold(Items.ELYTRA)) enter(Phase.WINGS);
        else stop();
    }

    private void prepareJump() {
        if (!hold(Items.MACE) || !npc.getElytraFlight().prepareRocket()) {
            stop();
            return;
        }
        if (npc.onGround()) npc.getJumpControl().jump();
        enter(Phase.JUMP);
    }

    private boolean clearAhead(ServerLevel level) {
        Vec3 ahead = npc.getDeltaMovement().scale(3);
        return npc.getElytraFlight().clearBox(level, npc.getBoundingBox().expandTowards(ahead).expandTowards(0, 2, 0));
    }

    /** Applied after LookControl, before the vanilla flight and rocket updates. */
    public void aim() {
        Vec3 delta = target.getEyePosition().subtract(npc.getEyePosition());
        if (phase == Phase.BOOST || phase == Phase.DIVE_BOOST || phase == Phase.POWERED_DESCENT) {
            delta = delta.add(targetVelocity.scale(5));
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        double distance = delta.horizontalDistance();
        double pitch = -Math.toDegrees(Math.atan2(delta.y, distance));
        if (phase == Phase.THROW || phase == Phase.LAUNCH) pitch = 90;
        if (phase == Phase.WINGS || phase == Phase.JUMP || phase == Phase.BOOST || phase == Phase.ARMOR && !rocketDescent) {
            pitch = -Math.toDegrees(Math.atan2(Math.max(5, climbY - npc.getY()), Math.max(0, distance - 1.5)));
        } else if (phase == Phase.DIVE_BOOST || phase == Phase.POWERED_DESCENT) {
            pitch = Mth.clamp(pitch, 25, 85);
        }
        if (distance > 0.2) {
            npc.setYRot(yaw);
            npc.setYHeadRot(yaw);
            npc.setYBodyRot(yaw);
        }
        npc.setXRot((float) pitch);
    }

    private boolean holdArmor() {
        restoreHand();
        for (int i = 0; i < npc.getInventory().getContainerSize(); i++) {
            ItemStack stack = npc.getInventory().getItem(i);
            if (npc.getEquipmentSlotForItem(stack) == EquipmentSlot.CHEST && SmartNpcItemUtil.isArmor(stack) && !bound(stack)) {
                return hold(stack.getItem());
            }
        }
        return hold(Items.AIR);
    }

    private boolean hold(Item item) {
        restoreHand();
        hand = new InventoryEquipmentSwap(EquipmentSlot.MAINHAND, item);
        if (item == Items.MACE && advanced) return hand.equip(npc, MaceCombatGoal::windBurstMace);
        return hand.equip(npc, stack -> stack.getItem() == item && (item != Items.ELYTRA || ElytraFlightAi.usableWings(stack)) && !bound(stack));
    }

    private void restoreHand() {
        if (hand != null) hand.restore(npc);
        hand = null;
    }

    @Override
    public void stop() {
        if (!active()) return;
        suppressRescue = !npc.onGround() && phase == Phase.DIVE;
        releaseSpear();
        npc.getElytraFlight().endBoost();
        restoreHand();
        phase = null;
        rocketDescent = false;
        if (advanced) npc.equipBestArmorFromInventory();
        npc.setXRot(0);
        npc.setCurrentAiState(PlayerNpcEntity.AI_IDLE);
        nextAttempt = npc.tickCount + npc.getRandom().nextIntBetweenInclusive(300, 600);
        target = null;
    }

    public void save(ValueOutput tag) {
        if (spear != null) spear.save(npc, tag, "MaceSpearSwap");
        if (hand != null) hand.save(npc, tag, "MaceHandSwap");
        if (active()) tag.putBoolean("MaceInterrupted", true);
        if (suppressRescue || phase == Phase.DIVE) tag.putBoolean("MaceDive", true);
        if (nextAttempt > npc.tickCount) tag.putInt("MaceCooldown", nextAttempt - npc.tickCount);
    }

    public void load(ValueInput tag) {
        nextAttempt = npc.tickCount + Mth.clamp(tag.getIntOr("MaceCooldown", 0), 0, 600);
        suppressRescue = tag.getBooleanOr("MaceDive", false);
        if (tag.getBooleanOr("MaceInterrupted", false)) {
            spear = new InventoryEquipmentSwap(EquipmentSlot.OFFHAND, npc.getOffhandItem().getItem());
            spear.load(npc, tag, "MaceSpearSwap");
            releaseSpear();
            hand = new InventoryEquipmentSwap(EquipmentSlot.MAINHAND, npc.getMainHandItem().getItem());
            hand.load(npc, tag, "MaceHandSwap");
            restoreHand();
            npc.setElytraGliding(false);
            npc.equipBestArmorFromInventory();
            nextAttempt = npc.tickCount + npc.getRandom().nextIntBetweenInclusive(300, 600);
        }
    }
}
