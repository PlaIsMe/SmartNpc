package com.pla.smart_npc.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class PlayerNpcGroundNavigation extends GroundPathNavigation {
    private static final int MAX_CLIMB_STALL_TICKS = 20;
    private static final double CLIMB_SPEED = 0.22D;
    private PathFinder pathFinder;
    private Path climbPath;
    private BlockPos climbTarget;
    private double climbProgressY;
    private int climbStallTicks;
    private int exitTicks;

    public PlayerNpcGroundNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new ClimbNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        this.pathFinder = new PathFinder(this.nodeEvaluator, maxVisitedNodes);
        return this.pathFinder;
    }

    /** Probes a set of alternatives without replacing the active route or its navigation target. */
    Path findCandidatePath(Set<BlockPos> targets, int range, float nodeMultiplier) {
        if (targets.isEmpty() || this.mob.getY() < this.level.getMinY() || !this.canUpdatePath()) {
            return null;
        }
        BlockPos origin = this.mob.blockPosition();
        int margin = range + 8;
        PathNavigationRegion region = new PathNavigationRegion(this.level,
                origin.offset(-margin, -margin, -margin), origin.offset(margin, margin, margin));
        net.minecraft.util.profiling.Profiler.get().push("smart_npc_candidate_path");
        try {
            return this.pathFinder.findPath(region, this.mob, targets, range, 0, nodeMultiplier);
        } finally {
            net.minecraft.util.profiling.Profiler.get().pop();
        }
    }

    @Override
    protected boolean canUpdatePath() {
        return super.canUpdatePath() || isLoadedClimbable(this.level, this.mob.blockPosition());
    }

    public boolean isTraversingLadder() {
        return this.climbPath != null && !this.climbPath.isDone()
                && (this.exitTicks > 0 || this.climbTarget != null || !this.mob.onGround() && this.mob.onClimbable());
    }

    boolean isTransferringFromLadder() {
        return this.exitTicks > 0 || this.climbTarget != null
                && !isLoadedClimbable(this.level, this.climbTarget);
    }

    @Override
    public boolean moveTo(Path path, double speed) {
        Path previous = this.getPath();
        if (!super.moveTo(path, speed)) {
            return false;
        }
        Path active = this.getPath();
        if (active != previous && !active.getTarget().equals(this.targetPos)) {
            // Paths from a selection probe have not been installed in vanilla's target state.
            this.targetPos = active.getTarget();
            this.reachRange = 0;
            this.resetStuckTimeout();
        }
        return true;
    }

    @Override
    public void tick() {
        Path path = this.getPath();
        if (path == null || path.isDone() || this.mob.isPassenger() || this.mob.isInWaterOrBubble() || this.mob.isInLava()) {
            this.resetClimb();
            super.tick();
            return;
        }
        if (this.climbPath != path) {
            this.resetClimb();
            this.climbPath = path;
        }

        Node previous = path.getPreviousNode();
        BlockPos next = path.getNextNodePos();
        if (previous != null && isClimbStep(previous.asBlockPos(), next)) {
            if (this.tickClimbStep(path, previous.asBlockPos(), next)) {
                return;
            }
        } else {
            this.climbTarget = null;
        }

        if (this.exitTicks > 0 && !path.isDone()) {
            this.exitTicks--;
            // MoveControl may still be in JUMPING until we touch ground. Cross the lip
            // explicitly while the feet are clear, including when the exit is sideways.
            BlockPos landing = path.getNextNodePos();
            Vec3 delta = Vec3.atBottomCenterOf(landing).subtract(this.mob.position());
            if (delta.horizontalDistanceSqr() <= 0.15D * 0.15D) {
                this.exitTicks = 0;
                this.driveClimb(0, Math.min(0, this.mob.getDeltaMovement().y), 0);
                return;
            }
            if (delta.y <= 0.02D && delta.y > -0.6D) {
                Vec3 step = new Vec3(delta.x, 0, delta.z).normalize().scale(Math.min(0.23D, delta.horizontalDistance()));
                if (hasBodySpace(this.level, this.mob, landing)
                        && this.level.noCollision(this.mob, this.mob.getBoundingBox().expandTowards(step))) {
                    this.driveClimb(step.x, 0.0D, step.z);
                    return;
                }
            }
        }
        this.exitTicks = 0;
        super.tick();
    }

    private static boolean isClimbStep(BlockPos from, BlockPos to) {
        return from.getX() == to.getX() && from.getZ() == to.getZ() && Math.abs(from.getY() - to.getY()) == 1;
    }

    private boolean tickClimbStep(Path path, BlockPos from, BlockPos to) {
        if (horizontalDistanceSqr(this.mob.position(), from) > 0.85D * 0.85D) {
            return false;
        }
        boolean up = to.getY() > from.getY();
        boolean destinationClimbable = isLoadedClimbable(this.level, to);
        int nextIndex = path.getNextNodeIndex() + 1;
        BlockPos landing = nextIndex < path.getNodeCount() ? path.getNodePos(nextIndex) : null;
        boolean hasTopExit = !destinationClimbable && up && this.level instanceof ServerLevel serverLevel
                && isLoadedClimbable(this.level, from) && landing != null
                && landing.getY() == to.getY() && !landing.equals(to)
                && PathNavigationAi.canStandAt(serverLevel, landing);
        if ((!destinationClimbable && !hasTopExit) || !hasBodySpace(this.level, this.mob, to)) {
            this.stop();
            return true;
        }
        double y = this.mob.getY();
        if (up ? y >= to.getY() : y <= to.getY() + 0.06D) {
            path.advance();
            if (!path.isDone() && path.getNextNodePos().getY() == to.getY()
                    && !path.getNextNodePos().equals(to)) {
                if (!this.selectLanding(path, to)) {
                    // No room at the destination. Settle back onto the ladder and
                    // leave another attempt to the owning goal's normal repath timer.
                    this.driveClimb(0, -0.15D, 0);
                    this.stop();
                    return true;
                }
                this.exitTicks = 8;
            }
            this.climbTarget = null;
            return !path.isDone() && isClimbStep(to, path.getNextNodePos());
        }

        if (!to.equals(this.climbTarget) || (up ? y - this.climbProgressY : this.climbProgressY - y) >= 0.04D) {
            this.climbTarget = to;
            this.climbProgressY = y;
            this.climbStallTicks = 0;
        } else if (++this.climbStallTicks >= MAX_CLIMB_STALL_TICKS) {
            this.stop();
            return true;
        }

        double dx = to.getX() + 0.5D - this.mob.getX();
        double dz = to.getZ() + 0.5D - this.mob.getZ();
        double motionY = up ? CLIMB_SPEED : -CLIMB_SPEED;
        if (dx * dx + dz * dz > 0.18D * 0.18D) {
            motionY = up && this.mob.onClimbable() ? 0.10D : 0.0D;
        }
        this.driveClimb(dx * 0.45D, motionY, dz * 0.45D);
        return true;
    }

    private boolean selectLanding(Path path, BlockPos rung) {
        // A leader waiting on the first block can push the follower straight back
        // down. Only adjust a final waypoint, keeping intermediate routes intact.
        if (path.getNextNodeIndex() != path.getNodeCount() - 1 || !(this.level instanceof ServerLevel level)) {
            return true;
        }
        BlockPos landing = path.getNextNodePos();
        if (level.getEntities(this.mob, bodyAt(this.mob, landing), entity -> entity.isPushable()).isEmpty()) {
            return true;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos side = landing.relative(direction);
            if (side.equals(rung) || side.distSqr(rung) > 2 || !PathNavigationAi.canStandAt(level, side)
                    || WalkNodeEvaluator.getPathTypeStatic(this.mob, side) != PathType.WALKABLE
                    || !level.noCollision(this.mob, bodyAt(this.mob, rung).minmax(bodyAt(this.mob, side)))
                    || !level.getEntities(this.mob, bodyAt(this.mob, side), entity -> entity.isPushable()).isEmpty()) {
                continue;
            }
            path.replaceNode(path.getNextNodeIndex(), path.getNextNode().cloneAndMove(side.getX(), side.getY(), side.getZ()));
            return true;
        }
        return false;
    }

    private void driveClimb(double x, double y, double z) {
        this.mob.getMoveControl().setWantedPosition(this.mob.getX(), this.mob.getY(), this.mob.getZ(), 0);
        this.mob.setSpeed(0);
        this.mob.setDeltaMovement(x, y, z);
    }

    @Override
    public void stop() {
        this.resetClimb();
        super.stop();
    }

    private void resetClimb() {
        this.climbPath = null;
        this.climbTarget = null;
        this.exitTicks = 0;
    }

    private static double horizontalDistanceSqr(Vec3 position, BlockPos cell) {
        double dx = position.x - (cell.getX() + 0.5D);
        double dz = position.z - (cell.getZ() + 0.5D);
        return dx * dx + dz * dz;
    }

    static boolean isLoadedClimbable(Level level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.hasChunkAt(pos) && isClimbable(level, pos);
    }

    private static boolean isClimbable(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.is(BlockTags.CLIMBABLE)) {
            return true;
        }
        if (state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN)) {
            BlockState below = level.getBlockState(pos.below());
            return below.getBlock() instanceof LadderBlock
                    && state.getValue(TrapDoorBlock.FACING) == below.getValue(LadderBlock.FACING);
        }
        return false;
    }

    private static AABB bodyAt(Mob mob, BlockPos pos) {
        return mob.getDimensions(mob.getPose()).makeBoundingBox(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
    }

    private static boolean hasBodySpace(Level level, Mob mob, BlockPos pos) {
        return level.hasChunkAt(pos) && level.isInWorldBounds(pos.above())
                && level.getWorldBorder().isWithinBounds(pos)
                && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty()
                && level.noCollision(mob, bodyAt(mob, pos));
    }

    private static final class ClimbNodeEvaluator extends WalkNodeEvaluator {
        @Override
        public Node getStart() {
            // Vanilla traces airborne starts down to the floor, even through an entire ladder.
            BlockPos feet = this.mob.blockPosition();
            return isLoadedClimbable(this.mob.level(), feet) ? this.getStartNode(feet) : super.getStart();
        }

        @Override
        public PathType getPathType(PathfindingContext context, int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            return isClimbable(context.level(), pos) ? PathType.WALKABLE : super.getPathType(context, x, y, z);
        }

        @Override
        public int getNeighbors(Node[] nodes, Node origin) {
            int count = super.getNeighbors(nodes, origin);
            BlockPos from = origin.asBlockPos();
            boolean onLadder = isLoadedClimbable(this.mob.level(), from);
            if (onLadder) {
                // A vanilla diagonal step onto the roof skips the last rung. A vanilla
                // drop off the side skips the bottom rungs and can cause fall damage.
                boolean continuesBelow = isClimbable(this.currentContext.level(), from.below());
                for (int i = 0; i < count;) {
                    if (nodes[i].y > origin.y || continuesBelow && nodes[i].y < origin.y) {
                        nodes[i] = nodes[--count];
                    } else {
                        i++;
                    }
                }
            }
            count = this.addClimbNeighbor(nodes, count, from.above(), onLadder);
            return this.addClimbNeighbor(nodes, count, from.below(), false);
        }

        private int addClimbNeighbor(Node[] nodes, int count, BlockPos pos, boolean allowTopExit) {
            Level world = this.mob.level();
            if (count == nodes.length || !world.hasChunkAt(pos)
                    || !world.isInWorldBounds(pos) || !world.isInWorldBounds(pos.above())
                    || !world.getWorldBorder().isWithinBounds(pos)) {
                return count;
            }
            boolean climbable = isClimbable(this.currentContext.level(), pos);
            if ((!climbable && (!allowTopExit || !this.hasTopExit(pos)))
                    || !this.currentContext.level().getFluidState(pos.above()).isEmpty()
                    || !this.currentContext.level().noCollision(this.mob, bodyAt(this.mob, pos))) {
                return count;
            }
            Node node = this.getNode(pos);
            for (int index = 0; index < count; index++) {
                if (nodes[index].equals(node)) {
                    return count;
                }
            }
            if (!node.closed) {
                node.type = PathType.WALKABLE;
                node.costMalus = 0;
                nodes[count++] = node;
            }
            return count;
        }

        private boolean hasTopExit(BlockPos pos) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos exit = pos.relative(direction);
                if (this.mob.level().hasChunkAt(exit)
                        && super.getPathType(this.currentContext, exit.getX(), exit.getY(), exit.getZ()) == PathType.WALKABLE
                        && this.currentContext.level().noCollision(this.mob, bodyAt(this.mob, exit))) {
                    return true;
                }
            }
            return false;
        }
    }
}
