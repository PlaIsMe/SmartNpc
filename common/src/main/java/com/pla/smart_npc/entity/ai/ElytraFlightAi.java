package com.pla.smart_npc.entity.ai;

import com.pla.smart_npc.ai.NpcGoalBridge;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.util.PlayerNpcHomeUtil;
import com.pla.smart_npc.util.PlayerNpcTeamUpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The controller steers. LivingEntity.travel handles Elytra physics and impacts. */
public final class ElytraFlightAi {
    public enum Purpose { EXPLORE, PURSUIT, RETREAT, HOME, SHORE, FALL, FOLLOW }

    public static final double MIN_PURSUIT_DISTANCE = 16.0D;
    public static final double MAX_PURSUIT_DISTANCE = 128.0D;
    private static final double ARRIVAL_DISTANCE = 2.5D;
    private static final double RESCUE_DROP = 8;
    private static final int MIDAIR_ROCKET_HOLD_TICKS = 5;
    private static final int[] OFFSETS = {0, 1, -1, 2, -2};
    private static final int[] SHORE_RADII = {4, 8, 12, 18, 24, 32, 44, 60, 80, 96};
    private final PlayerNpcEntity npc;
    private final InventoryEquipmentSwap wings = new InventoryEquipmentSwap(EquipmentSlot.CHEST, Items.ELYTRA);
    private final InventoryEquipmentSwap rockets = new InventoryEquipmentSwap(EquipmentSlot.OFFHAND, Items.FIREWORK_ROCKET);
    private final InventoryEquipmentSwap mainHandRockets = new InventoryEquipmentSwap(EquipmentSlot.MAINHAND, Items.FIREWORK_ROCKET);
    private BlockPos landing;
    private Purpose purpose;
    private FireworkRocketEntity boost;
    private boolean launched;
    private boolean arriving;
    private boolean flaring;
    private Vec3 approachDirection;
    private double lastDistance;
    private boolean climbingToTarget;
    private int nextBoostCheck;
    private InteractionHand pendingBoostHand;
    private int ticks;
    private int nextExploration;
    private int nextShoreAttempt;

    public ElytraFlightAi(PlayerNpcEntity npc) {
        this.npc = npc;
    }

    public boolean active() {
        return landing != null;
    }

    public boolean pursuing() {
        return active() && purpose == Purpose.PURSUIT;
    }

    public boolean validEnemy(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && target.level() == npc.level() && npc.canAttack(target)
                && !(target instanceof Player player && (player.isCreative() || player.isSpectator()))
                && !npc.isAlliedTo(target) && !target.isAlliedTo(npc);
    }

    public boolean isTracking(@Nullable LivingEntity target) {
        return pursuing() && validEnemy(target) && npc.distanceToSqr(target) <= MAX_PURSUIT_DISTANCE * MAX_PURSUIT_DISTANCE;
    }

    public boolean awaitingRetaliationLaunch(@Nullable LivingEntity target) {
        // The target selector can run before the movement goal gets its first chance to launch.
        if (target == null || target != npc.getLastHurtByMob() || active()
                || npc.tickCount - npc.getLastHurtByMobTimestamp() > 40) return false;
        Vec3 delta = target.position().subtract(npc.position());
        return needsPursuitFlight(delta) && validEnemy(target) && canPursueByElytra(target, delta.horizontalDistance());
    }

    public boolean needsPursuitFlight(Vec3 delta) {
        return delta.y > 2 || delta.horizontalDistance() >= MIN_PURSUIT_DISTANCE;
    }

    public boolean canFlyToLeader(ServerLevel level, LivingEntity leader) {
        Vec3 delta = leader.position().subtract(npc.position());
        double launchRange = leader.isFallFlying() ? 8 : 24;
        return delta.lengthSqr() >= launchRange * launchRange && (delta.y > 2 || delta.horizontalDistance() >= ARRIVAL_DISTANCE)
                && canTrackLeader(level, leader)
                && canPlanGroundLaunch() && !npc.isUsingItem() && clearTakeoff(level);
    }

    private boolean canTrackLeader(ServerLevel level, @Nullable LivingEntity leader) {
        return leader != null && npc.isTeamFollower() && leader.getUUID().equals(npc.getTeamLeaderUuid())
                && leader.level() == level && leader.isAlive() && !leader.isRemoved() && !leader.isSpectator()
                && !NpcGoalBridge.blocksFollowing(npc) && npc.distanceToSqr(leader) <= MAX_PURSUIT_DISTANCE * MAX_PURSUIT_DISTANCE
                && level.hasChunkAt(leader.blockPosition()) && level.getWorldBorder().isWithinBounds(leader.blockPosition());
    }

    public boolean canLaunch() {
        return npc.tickCount >= nextExploration && canPlanGroundLaunch() && !npc.isUsingItem();
    }

    public boolean canPlanGroundLaunch() {
        // The selector stops a running bow or shield goal before launch rechecks the hands.
        return npc.onGround() && !npc.isInWater() && canPrepareFlight() && hasEquipment();
    }

    private boolean canPrepareFlight() {
        return !active() && !npc.isMaceAttacking() && !npc.isFallFlying() && !npc.isPassenger()
                && !npc.isSleeping() && !npc.isHealing()
                && !npc.isInLava() && !npc.isOnFire() && !npc.hasEffect(MobEffects.LEVITATION)
                && !npc.isFishingRodCast(InteractionHand.OFF_HAND) && !npc.isClearingCombatObstruction();
    }

    public boolean canPursueByElytra(LivingEntity target, double horizontalDistance) {
        float fleeAt = npc.getSmartNpcFleeHealthRatio(target, 0.4F);
        return !npc.isInWater() && horizontalDistance <= MAX_PURSUIT_DISTANCE
                && npc.getHealth() / npc.getMaxHealth() > fleeAt
                && canPrepareFlight() && hasEquipment();
    }

    public static boolean usableWings(ItemStack stack) {
        // Leave enough durability for a longer than expected approach.
        return stack.is(Items.ELYTRA) && LivingEntity.canGlideUsing(stack, EquipmentSlot.CHEST) && stack.getMaxDamage() - stack.getDamageValue() >= 8;
    }

    public static boolean safeRocket(ItemStack stack) {
        if (!stack.is(Items.FIREWORK_ROCKET)) return false;
        Fireworks data = stack.get(DataComponents.FIREWORKS);
        return data == null || data.explosions().isEmpty() && data.flightDuration() >= 0 && data.flightDuration() <= 3;
    }

    private boolean hasEquipment() {
        ItemStack chest = npc.getItemBySlot(EquipmentSlot.CHEST);
        return (usableWings(chest) || !EnchantmentHelper.has(chest, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE) && npc.hasInventoryItem(ElytraFlightAi::usableWings))
                && (safeRocket(npc.getOffhandItem()) || safeRocket(npc.getMainHandItem()) || npc.hasInventoryItem(ElytraFlightAi::safeRocket));
    }

    public boolean clearTakeoff(ServerLevel level) {
        return clearAbove(level, 4);
    }

    private boolean clearAbove(ServerLevel level, double rise) {
        // A mob flush against a cliff can still rise in its own unobstructed column.
        return clearBox(level, npc.getBoundingBox().deflate(1.0E-5).expandTowards(0, rise, 0));
    }

    @Nullable
    public BlockPos findLanding(ServerLevel level, Vec3 direction, double range, Purpose purpose) {
        if (!level.canSeeSky(npc.blockPosition().above()) || !clearTakeoff(level)) return null;
        Vec3 heading = horizontal(direction);
        if (heading.lengthSqr() < 0.01) heading = Vec3.directionFromRotation(0, npc.getYRot());
        double step = purpose == Purpose.EXPLORE ? 70 : 25;
        for (int offset : OFFSETS) {
            double distance = range - (Math.abs(offset) == 2 ? 12 : 0);
            Vec3 end = npc.position().add(heading.yRot((float) Math.toRadians(step * offset)).scale(distance));
            BlockPos pad = surface(level, BlockPos.containing(end));
            if (pad != null && safeLanding(level, pad)) return pad;
        }
        return null;
    }

    public boolean canFlyHome(ServerLevel level, PlayerNpcHomeUtil.HomeArea home) {
        Vec3 delta = Vec3.atBottomCenterOf(PlayerNpcHomeUtil.center(home)).subtract(npc.position());
        return delta.horizontalDistance() >= 32 && canPlanGroundLaunch() && !npc.isUsingItem() && clearTakeoff(level);
    }

    public boolean tryReturnHome(ServerLevel level, PlayerNpcHomeUtil.HomeArea home) {
        if (!canFlyHome(level, home)) return false;
        BlockPos center = PlayerNpcHomeUtil.center(home);
        Vec3 delta = Vec3.atBottomCenterOf(center).subtract(npc.position());
        double distance = delta.horizontalDistance();

        // Approach from outside the footprint so ground navigation can use the door.
        Direction side = Direction.getApproximateNearest(-delta.x, 0, -delta.z);
        for (int i = 0; distance <= 112 && i < 4; i++, side = side.getClockWise()) {
            int span = side.getAxis() == Direction.Axis.X ? home.width() : home.depth();
            BlockPos pad = surface(level, center.relative(side, span / 2 + 3));
            if (pad != null && Math.abs(pad.getY() - center.getY()) <= 3 && safeLanding(level, pad)
                    && Vec3.atBottomCenterOf(pad).subtract(npc.position()).horizontalDistance() >= 16) {
                launch(pad, Purpose.HOME);
                return active();
            }
        }
        // A faraway house may be unloaded. Fly a shorter leg toward it in loaded terrain.
        Vec3 heading = horizontal(delta);
        for (double leg = Math.min(80, distance - 16); leg >= 24; leg -= 12) {
            BlockPos pad = surface(level, BlockPos.containing(npc.position().add(heading.scale(leg))));
            if (pad != null && !PlayerNpcHomeUtil.isInsideFootprint(home, pad) && safeLanding(level, pad)) {
                launch(pad, Purpose.HOME);
                return active();
            }
        }
        return false;
    }

    @Nullable
    public BlockPos findShore(ServerLevel level) {
        if (npc.tickCount < nextShoreAttempt || !canPrepareFlight() || npc.isUsingItem() || !hasEquipment()) return null;
        double depth = npc.getFluidHeight(FluidTags.WATER);
        Vec3 waterline = npc.position().add(0, depth + 0.2, 0);
        if (depth <= 0 || !clear(level, waterline, waterline.add(0, 5, 0))) return null;

        // First rule out an easy swim, then sample progressively farther loaded columns.
        double phase = npc.getRandom().nextDouble() * Math.PI / 6;
        for (int radius : SHORE_RADII) {
            for (int i = 0; i < 12; i++) {
                double angle = phase + i * Math.PI / 6;
                BlockPos column = BlockPos.containing(waterline.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
                BlockPos pad = surface(level, column);
                if (pad == null) continue;
                if (radius <= 12) {
                    if (Math.abs(pad.getY() - waterline.y) <= 2 && safeFeet(level, pad)) return null;
                } else if (safeLanding(level, pad)) {
                    return pad;
                }
            }
        }
        return null;
    }

    @Nullable
    private BlockPos surface(ServerLevel level, BlockPos column) {
        if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) return null;
        BlockPos pad = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        if (!level.isInWorldBounds(pad.below()) || !level.getFluidState(pad.below()).isEmpty()) return null;
        return pad;
    }

    private boolean safeLanding(ServerLevel level, BlockPos pad) {
        if (!level.hasChunkAt(pad) || !level.canSeeSky(pad)) return false;
        for (BlockPos column : BlockPos.betweenClosed(pad.offset(-1, 0, -1), pad.offset(1, 0, 1))) {
            BlockPos feet = surface(level, column);
            if (feet == null || Math.abs(feet.getY() - pad.getY()) > 1 || !safeFeet(level, feet)) return false;
        }
        return true;
    }

    private boolean safeFeet(ServerLevel level, BlockPos feet) {
        return PathNavigationAi.canStandAt(level, feet) && !level.getBlockState(feet.below()).is(Blocks.MAGMA_BLOCK)
                && !level.getBlockState(feet).is(BlockTags.FIRE) && !level.getBlockState(feet).is(Blocks.SWEET_BERRY_BUSH);
    }

    // Short swept boxes cover the whole body, including diagonal corners, without loading terrain.
    private boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        AABB box = new AABB(from, to).inflate(0.55, 0, 0.55).expandTowards(0, 1.8, 0);
        return clearBox(level, box);
    }

    public boolean clearBox(ServerLevel level, AABB box) {
        BlockPos min = BlockPos.containing(box.minX, box.minY, box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        return level.isInWorldBounds(min) && level.isInWorldBounds(max) && level.getWorldBorder().isWithinBounds(min)
                && level.getWorldBorder().isWithinBounds(max) && level.hasChunksAt(min, max)
                && !level.getBlockCollisions(npc, box).iterator().hasNext() && !level.containsAnyLiquid(box);
    }

    public void launch(BlockPos pad, Purpose purpose) {
        boolean fromWater = purpose == Purpose.SHORE;
        if (fromWater ? !npc.isInWater() || npc.isUnderWater() : !npc.onGround() || npc.isInWater()) return;
        if (npc.isUsingItem() || !canPrepareFlight()
                || purpose == Purpose.EXPLORE && npc.tickCount < nextExploration
                || !wings.equip(npc, ElytraFlightAi::usableWings)) return;
        if (!prepareRocket()) {
            wings.restore(npc);
            return;
        }
        beginFlight(pad, purpose);
        if (fromWater) {
            // A single breach at the surface. Wait for dry air before opening the wings.
            nextShoreAttempt = npc.tickCount + 60;
            npc.setDeltaMovement(0, 0.58, 0);
            npc.needsSync = true;
        } else {
            npc.getJumpControl().jump();
        }
    }

    private void beginFlight(BlockPos pad, Purpose purpose) {
        this.landing = pad;
        this.purpose = purpose;
        climbingToTarget = (purpose == Purpose.PURSUIT || purpose == Purpose.FOLLOW) && pad.getY() - npc.getY() > 2;
        ticks = 0;
        launched = false;
        arriving = false;
        flaring = false;
        approachDirection = null;
        lastDistance = 0;
        nextBoostCheck = 0;
        npc.setSprinting(false);
        npc.getNavigation().stop();
        npc.getMoveControl().setWantedPosition(npc.getX(), npc.getY(), npc.getZ(), 0);
        npc.setCurrentAiState(switch (purpose) {
            case EXPLORE -> "ai.player_npc.elytra_explore";
            case RETREAT -> "ai.player_npc.elytra_retreat";
            case PURSUIT -> "ai.player_npc.elytra_pursuit";
            case HOME -> "ai.player_npc.elytra_home";
            case SHORE -> "ai.player_npc.elytra_shore";
            case FALL -> "ai.player_npc.elytra_fall";
            case FOLLOW -> "ai.player_npc.elytra_follow";
        });
        npc.setCurrentAiDetail(pad.toShortString());
    }

    public void tryFallRescue(ServerLevel level) {
        if (npc.onGround() || npc.getDeltaMovement().y >= 0 || npc.isFallFlying() || npc.isNoAi()
                || !npc.isAlive() || npc.isPassenger() || npc.isSleeping() || npc.isInWater()
                || npc.isInLava() || npc.onClimbable() || npc.hasEffect(MobEffects.LEVITATION)
                || npc.hasEffect(MobEffects.SLOW_FALLING)) return;

        // Include the first fraction of a block already fallen when stepping off an eight-block edge.
        double depth = RESCUE_DROP - Math.min(1, npc.fallDistance);
        AABB below = npc.getBoundingBox().deflate(1.0E-5).expandTowards(0, -depth, 0);
        if (!clearBox(level, below)) return;
        ItemStack chest = npc.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(Items.ELYTRA) && EnchantmentHelper.has(chest, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) return;
        if (!wings.equip(npc, ElytraFlightAi::usableWings)) return;

        // The drop supplies the airspeed. Keep the offhand free, including a survival totem.
        beginFlight(findGlideLanding(level), Purpose.FALL);
        launched = true;
        npc.setElytraGliding(true);
    }

    private BlockPos findGlideLanding(ServerLevel level) {
        Vec3 motion = npc.getDeltaMovement();
        Vec3 forward = motion.horizontalDistance() > 0.05 ? horizontal(motion) : Vec3.directionFromRotation(0, npc.getYRot());
        for (int offset : OFFSETS) {
            Vec3 heading = forward.yRot(offset * Mth.TWO_PI / OFFSETS.length);
            BlockPos pad = surface(level, BlockPos.containing(npc.position().add(heading.scale(8))));
            if (pad != null && pad.getY() <= npc.getY() - 3 && safeLanding(level, pad)
                    && corridor(level, heading, 8, -3)) return pad;
        }
        // In a shaft or below a roof, use the clear column directly under the NPC.
        return npc.blockPosition();
    }

    public void steer(ServerLevel level) {
        ticks++;
        boolean breaching = purpose == Purpose.SHORE && !launched && ticks <= 8;
        if (!npc.isAlive() || npc.isPassenger() || (npc.isInWater() && !breaching) || npc.isInLava()
                || npc.hasEffect(MobEffects.LEVITATION) || npc.isNoAi()
                || !npc.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)
                || !LivingEntity.canGlideUsing(npc.getItemBySlot(EquipmentSlot.CHEST), EquipmentSlot.CHEST)) {
            finish();
            return;
        }
        if (breaching && npc.isInWater()) return;
        if (purpose == Purpose.RETREAT && npc.getTarget() != null) npc.setTarget(null);
        LivingEntity target = npc.getTarget();
        if (!pursuing() && purpose != Purpose.FALL && target != null && target == npc.getLastHurtByMob() && validEnemy(target)
                && npc.distanceToSqr(target) <= MAX_PURSUIT_DISTANCE * MAX_PURSUIT_DISTANCE
                && npc.getHealth() / npc.getMaxHealth() > npc.getSmartNpcFleeHealthRatio(target, 0.4F)) {
            purpose = Purpose.PURSUIT;
            arriving = false;
            npc.setCurrentAiState("ai.player_npc.elytra_pursuit");
        }
        boolean following = purpose == Purpose.FOLLOW;
        LivingEntity destination = following ? PlayerNpcTeamUpManager.resolveLeader(npc) : target;
        boolean tracking = following ? canTrackLeader(level, destination) : isTracking(target);
        boolean airborneLeader = following && tracking && destination.isFallFlying();
        Vec3 delta = Vec3.atBottomCenterOf(landing).subtract(npc.position());
        if (tracking) {
            delta = destination.position().subtract(npc.position());
            if (delta.y > 2) climbingToTarget = true;
            if (delta.y < -0.6) climbingToTarget = false;
            if (!landing.equals(destination.blockPosition())) {
                landing = destination.blockPosition();
                npc.setCurrentAiDetail(landing.toShortString());
            }
            // Match the leader's course at close range instead of diving or circling them.
            if (airborneLeader && delta.horizontalDistance() < 7 && Math.abs(delta.y) < 5) {
                Vec3 course = destination.getDeltaMovement();
                if (course.horizontalDistance() < 0.1) course = destination.getLookAngle();
                delta = delta.add(horizontal(course).scale(9));
            }
        }
        Vec3 heading = horizontal(delta);
        if (!launched) {
            face(heading, -25);
            if (ticks > 16 || (pursuing() || following) && (!tracking || !climbingToTarget && delta.horizontalDistance() < ARRIVAL_DISTANCE)) {
                finish();
            } else if (!npc.onGround() && npc.getDeltaMovement().y <= 0) {
                boolean ready = clearTakeoff(level) && (tracking || safeLanding(level, landing));
                if (!ready || !fireRocket(level)) finish();
                else guideFlight(level, delta, heading, airborneLeader);
            }
            return;
        }
        if (npc.onGround() || !npc.isFallFlying()) {
            finish();
            return;
        }
        if (purpose == Purpose.FALL || (pursuing() || following) && !tracking) {
            descend(level, purpose == Purpose.FALL ? delta : Vec3.ZERO);
            return;
        }
        if (!tracking && ticks % 5 == 0 && delta.horizontalDistance() < 16 && !safeLanding(level, landing)) {
            adjustLanding(level);
            delta = Vec3.atBottomCenterOf(landing).subtract(npc.position());
            heading = horizontal(delta);
        }
        guideFlight(level, delta, heading, airborneLeader);
    }

    private void adjustLanding(ServerLevel level) {
        // Terrain can change in flight. Pick a new dry approach before committing to descent.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos alternate = surface(level, landing.relative(side, 4));
            if (alternate != null && safeLanding(level, alternate)) {
                landing = alternate;
                npc.setCurrentAiDetail(landing.toShortString());
                arriving = false;
                return;
            }
        }
    }

    private void guideFlight(ServerLevel level, Vec3 delta, Vec3 heading, boolean airborneLeader) {
        double distance = delta.horizontalDistance();
        double closingSpeed = lastDistance - distance;
        lastDistance = distance;
        if (climbingToTarget && distance <= 4) {
            // Clear the lip before steering across it, even when X/Z already match.
            arriving = false;
            approachDirection = null;
            if (!clearAbove(level, 2)) {
                descend(level, Vec3.ZERO);
                return;
            }
            face(distance < 0.1 ? Vec3.directionFromRotation(0, npc.getYRot()) : heading, -88);
            boostIfNeeded(level);
            return;
        }
        // A roof between us and the enemy is a landing surface once our X/Z align.
        // Resume pursuit if the runner pulls away again, without oscillating at the threshold.
        Vec3 velocity = npc.getDeltaMovement();
        double speed = velocity.horizontalDistance();
        double approach = Math.clamp(speed * 4, ARRIVAL_DISTANCE, 7);
        // An unpowered glide takes several ticks to build downward speed. Start the
        // dive early enough to use that momentum, but only with a clear approach.
        if (!airborneLeader && delta.y < -1 && delta.y >= -5 && distance < 18
                && (boost == null || boost.isRemoved()) && closingSpeed > 0.6) {
            double diveTicks = Math.sqrt(-delta.y * 28) + Math.min(0, velocity.y) * 10;
            if (distance <= Math.min(speed, closingSpeed) * diveTicks && corridor(level, heading, distance, delta.y + 1)) {
                approach = distance;
            }
        }
        arriving = !airborneLeader && (distance <= approach || arriving && distance <= 10);
        if (arriving) {
            descend(level, delta);
            return;
        }
        approachDirection = null;
        flaring = false;
        double lookAhead = Math.min(distance, Math.clamp(speed * 8, 6, 14));
        double drop = Math.clamp((distance - 3) * 0.6, 0, 2);
        Vec3 forward = horizontal(velocity);
        boolean blocked = !corridor(level, heading, lookAhead, -drop)
                || speed > 0.2 && forward.dot(heading) < 0.98 && !corridor(level, forward, lookAhead, -drop);
        double aimHeight = delta.y + (airborneLeader ? 0 : Math.clamp((distance - 2) * 0.45, 0, 4));
        float pitch = (float) Math.clamp(-Math.toDegrees(Math.atan2(aimHeight, distance)), -60, 35);
        if (blocked) {
            // Stay pointed at the runner. Climb steeply when the wall is already close.
            boolean close = !corridor(level, heading, 4, 0)
                    || speed > 0.2 && !corridor(level, forward, 4, 0);
            BlockPos ahead = BlockPos.containing(npc.position().add(heading.scale(lookAhead)));
            if (!level.hasChunkAt(ahead) || !level.getWorldBorder().isWithinBounds(ahead)
                    || !clearAbove(level, 3)) {
                descend(level, Vec3.ZERO);
                return;
            }
            pitch = close ? -88 : -48;
        }
        face(heading, pitch);
        // Coast between boosts. Never stack rockets, or boost merely to finish a short descent.
        boolean coastingDown = delta.y < -3 && distance < 20;
        if (blocked || !coastingDown && (speed < 0.5 && distance > 5 || distance > 10 && (speed < 1.1 || aimHeight > 1))) {
            boostIfNeeded(level);
        } else if (pendingBoostHand != null) {
            releaseRockets();
        }
    }

    private void boostIfNeeded(ServerLevel level) {
        if (boost != null && !boost.isRemoved()) return;
        if (pendingBoostHand != null && !safeRocket(npc.getItemInHand(pendingBoostHand))) {
            releaseRockets();
        }
        if (npc.tickCount < nextBoostCheck) return;
        // Takeoff already shows the rocket during the jump. Between boosts the client needs
        // separate equipment updates for the swap and restoration, even on the last rocket.
        if (pendingBoostHand == null) {
            if (!prepareRocket()) {
                nextBoostCheck = npc.tickCount + 10;
                return;
            }
            pendingBoostHand = rocketHand();
            nextBoostCheck = npc.tickCount + MIDAIR_ROCKET_HOLD_TICKS;
            return;
        }
        if (!fireRocket(level)) nextBoostCheck = npc.tickCount + 10;
    }

    private void descend(ServerLevel level, Vec3 delta) {
        if (pendingBoostHand != null) releaseRockets();
        Vec3 velocity = npc.getDeltaMovement();
        // Keep a steady course past the initial glide waypoint or through touchdown.
        if (approachDirection == null) {
            approachDirection = delta.horizontalDistance() > 0.1 ? horizontal(delta) : Vec3.directionFromRotation(0, npc.getYRot());
        } else if (arriving && delta.horizontalDistance() > 1 && delta.dot(approachDirection) > 0) {
            approachDirection = horizontal(delta);
        }
        // Steer the last few blocks directly into the landing. An active rocket
        // responds to pitch immediately while an unpowered glide needs a steeper dive.
        boolean powered = boost != null && !boost.isRemoved();
        if (arriving && delta.y >= -4 && delta.y <= 0 && (powered || velocity.y > -0.8)) {
            face(approachDirection, powered && delta.horizontalDistance() > 3 ? 42 : 80);
            return;
        }
        double clearance = Math.clamp(-velocity.y * 10, 4, 14);
        if (flaring) clearance = 14;
        flaring = !clearBox(level, npc.getBoundingBox().deflate(1.0E-5).expandTowards(0, -clearance, 0));
        float pitch = 58;
        if (flaring) {
            // Pull up on approach. A late flare can still end in a damaging impact.
            pitch = velocity.y < -0.45 ? -18 : 20;
        } else if (!corridor(level, approachDirection, 4, 0)) {
            pitch = 85;
        }
        face(approachDirection, pitch);
    }

    private boolean fireRocket(ServerLevel level) {
        if (!boostWithRocket(level)) return false;
        launched = true;
        ticks = 0;
        return true;
    }

    public boolean mainHandReserved() {
        return mainHandRockets.active();
    }

    public boolean prepareRocket() {
        if (safeRocket(npc.getMainHandItem())) return true;
        if (mainHandReserved()) return false;
        return (npc.holdsSurvivalTotem() ? mainHandRockets : rockets).equip(npc, ElytraFlightAi::safeRocket);
    }

    private InteractionHand rocketHand() {
        return safeRocket(npc.getMainHandItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
    }

    // Restore the actual pre-boost item before the caller resumes its flight or combat sequence.
    public boolean boostWithRocket(ServerLevel level) {
        try {
            if (!usableWings(npc.getItemBySlot(EquipmentSlot.CHEST)) || npc.onGround()) return false;
            if (pendingBoostHand == null && !prepareRocket()) return false;
            InteractionHand hand = pendingBoostHand != null ? pendingBoostHand : rocketHand();
            ItemStack held = npc.getItemInHand(hand);
            if (!safeRocket(held)) return false;
            npc.setElytraGliding(true);
            boost = new FireworkRocketEntity(level, held.copyWithCount(1), npc);
            if (!level.addFreshEntity(boost)) {
                boost = null;
                return false;
            }
            npc.swing(hand, held.getInteractAnimation(), true);
            held.shrink(1);
            return true;
        } finally {
            releaseRockets();
        }
    }

    private boolean corridor(ServerLevel level, Vec3 heading, double distance, double rise) {
        Vec3 start = npc.position();
        Vec3 end = start.add(heading.scale(distance)).add(0, rise, 0);
        Vec3 last = start;
        for (int i = 1; i <= 4; i++) {
            Vec3 point = start.lerp(end, i * 0.25);
            if (!clear(level, last, point)) return false;
            last = point;
        }
        return true;
    }

    private static Vec3 horizontal(Vec3 vector) {
        return new Vec3(vector.x, 0, vector.z).normalize();
    }

    private void face(Vec3 direction, float pitch) {
        float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setXRot(pitch);
    }

    public void releaseRockets() {
        pendingBoostHand = null;
        nextBoostCheck = 0;
        mainHandRockets.restore(npc);
        rockets.restore(npc);
    }

    private void finish() {
        endBoost();
        wings.restore(npc);
        nextExploration = npc.tickCount + (launched ? 200 : 40);
        landing = null;
        npc.setXRot(0);
    }

    public void endBoost() {
        npc.setElytraGliding(false);
        stopRocketBoost();
    }

    public void stopRocketBoost() {
        // An attached long-duration rocket would otherwise kick in again on an immediate relaunch.
        if (boost != null && !boost.isRemoved()) boost.discard();
        releaseRockets();
        boost = null;
    }

    public void save(ValueOutput tag) {
        if (nextExploration > npc.tickCount) tag.putInt("ElytraCooldown", nextExploration - npc.tickCount);
        rockets.save(npc, tag, "RocketSwapSlot");
        mainHandRockets.save(npc, tag, "MainHandRocketSwapSlot");
        if (!active()) return;
        wings.save(npc, tag, "ElytraSwapSlot");
        tag.putLong("ElytraLanding", landing.asLong());
        tag.putBoolean("ElytraLaunched", launched);
        tag.putString("ElytraPurpose", purpose.name());
    }

    public void load(ValueInput tag) {
        nextExploration = npc.tickCount + Math.clamp(tag.getIntOr("ElytraCooldown", 0), 0, 200);
        landing = null;
        boost = null;
        rockets.load(npc, tag, "RocketSwapSlot");
        mainHandRockets.load(npc, tag, "MainHandRocketSwapSlot");
        // Re-evaluate the route and start a fresh hold after loading, without spending a rocket.
        releaseRockets();
        if (tag.getLong("ElytraLanding").isEmpty()) return;
        wings.load(npc, tag, "ElytraSwapSlot");
        landing = BlockPos.of(tag.getLongOr("ElytraLanding", 0L));
        purpose = tag.getBooleanOr("ElytraPursuit", false) ? Purpose.PURSUIT : tag.getBooleanOr("ElytraRetreat", false) ? Purpose.RETREAT : Purpose.EXPLORE;
        for (Purpose saved : Purpose.values()) {
            if (saved.name().equals(tag.getStringOr("ElytraPurpose", ""))) purpose = saved;
        }
        launched = tag.getBooleanOr("ElytraLaunched", false);
        ticks = 0;
        // A reloaded pursuit descends unless the NPC has a valid live combat target.
        if (!launched || !npc.isFallFlying()) finish();
        else npc.setElytraGliding(true);
    }
}
