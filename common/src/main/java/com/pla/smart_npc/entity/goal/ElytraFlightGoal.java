package com.pla.smart_npc.entity.goal;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.ai.ElytraFlightAi;
import com.pla.smart_npc.entity.ai.ElytraFlightAi.Purpose;
import com.pla.smart_npc.util.PlayerNpcAiWorkBudget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.function.Predicate;

/** Exploration goes through routine work admission. Combat and completing an airborne landing do not. */
public final class ElytraFlightGoal extends Goal {
    private final PlayerNpcEntity npc;
    private final Predicate<ServerLevel> explore;
    private final CanUseThrottle throttle = new CanUseThrottle(30);
    private final CanUseThrottle shoreThrottle = new CanUseThrottle(20);
    private int nextCombatCheck;
    private BlockPos landing;
    private Purpose purpose;

    public ElytraFlightGoal(PlayerNpcEntity npc, @Nullable Predicate<ServerLevel> explore) {
        this.npc = npc;
        this.explore = explore;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (!(npc.level() instanceof ServerLevel level) || !npc.isAlive() || npc.isNoAi()) return false;
        ElytraFlightAi flight = npc.getElytraFlight();
        // Resume control on load or when the work wrapper released its worker during a glide.
        if (flight.active()) return explore == null;
        if (explore == null && npc.isInWater()) {
            if (!npc.getWaterTravelAi().needsDistantShore() || !shoreThrottle.canCheck(npc)) return false;
            purpose = Purpose.SHORE;
            landing = flight.findShore(level);
            return landing != null;
        }
        LivingEntity target = npc.getTarget();
        if ((explore != null) != (target == null)) return false;
        Vec3 direction;
        double range;
        if (target == null) {
            if (!throttle.canCheck(npc) || !flight.canLaunch() || !explore.test(level) || npc.getUpwardEscapeTarget() != null
                    || npc.getHoleEscapeCooldown() > 0 || npc.getHealth() < npc.getMaxHealth() * 0.7F
                    || !PlayerNpcAiWorkBudget.tryAcquire(level, npc)) return false;
            purpose = Purpose.EXPLORE;
            direction = Vec3.directionFromRotation(0, npc.getRandom().nextFloat() * 360);
            range = 60;
        } else {
            if (!flight.validEnemy(target)) return false;
            Vec3 delta = target.position().subtract(npc.position());
            double distance = delta.horizontalDistance();
            float health = npc.getHealth() / npc.getMaxHealth();
            float fleeAt = npc.getSmartNpcFleeHealthRatio(target, 0.4F);
            if (npc.tickCount < nextCombatCheck || !npc.onGround()) return false;
            if (health <= fleeAt && (distance <= 18 || health <= fleeAt * 0.65)) {
                if (!flight.canPlanGroundLaunch()) return false;
                purpose = Purpose.RETREAT;
                direction = delta.reverse();
                range = 48;
            } else {
                if (!flight.needsPursuitFlight(delta) || !flight.canPursueByElytra(target, distance)) return false;
                // Only validate takeoff here. The runner may already be behind a wall.
                nextCombatCheck = npc.tickCount + 10;
                purpose = Purpose.PURSUIT;
                landing = target.blockPosition();
                return flight.clearTakeoff(level);
            }
            // The first retreat decision must happen before ground fleeing clears the target.
            nextCombatCheck = npc.tickCount + 20 + npc.getRandom().nextInt(10);
        }
        landing = flight.findLanding(level, direction, range, purpose);
        return landing != null;
    }

    @Override
    public void start() {
        ElytraFlightAi flight = npc.getElytraFlight();
        if (!flight.active() && landing != null) flight.launch(landing, purpose);
        landing = null;
    }

    @Override
    public boolean canContinueToUse() {
        return npc.isAlive() && !npc.isNoAi() && npc.getElytraFlight().active();
    }

    @Override
    public boolean isInterruptable() {
        return !npc.getElytraFlight().active();
    }

    @Override
    public void stop() {
        if (!npc.getElytraFlight().active()) npc.setCurrentAiState(PlayerNpcEntity.AI_IDLE);
    }
}
