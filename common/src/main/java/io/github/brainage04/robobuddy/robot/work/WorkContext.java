package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.RobotEntity;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** What every work task shares: the companion, its work area, and spots it gave up on. */
public final class WorkContext {
    /**
     * Ticks one container visit takes. The vanilla Copper Golem takes {@code
     * TransportItemsBetweenContainers.TARGET_INTERACTION_TIME} (60).
     */
    public static final int CONTAINER_INTERACT_TICKS = 14;

    public static final double WORK_SPEED = 1.2;
    public static final double REACH_SQR = 6.25;
    private static final int BLOCK_TICKS = 200;
    private static final int PRESS_COOLDOWN_TICKS = 100;

    public final RobotEntity robot;
    public final ServerLevel level;
    private final Long2LongOpenHashMap blocked = new Long2LongOpenHashMap();
    private final Long2LongOpenHashMap pressCooldown = new Long2LongOpenHashMap();
    private @Nullable BlockPos pendingPress;

    public WorkContext(final @NotNull RobotEntity robot, final @NotNull ServerLevel level) {
        this.robot = robot;
        this.level = level;
    }

    public @NotNull BlockPos center() {
        final BlockPos home = this.robot.getHomePos();
        return home != null ? home : this.robot.blockPosition();
    }

    public @NotNull List<ContainerTarget> containers() {
        return ContainerScanner.scan(
                this.level,
                this.center(),
                RobotEntity.WORK_RADIUS,
                RobotEntity.WORK_RADIUS_VERTICAL);
    }

    public boolean isBlocked(final @NotNull BlockPos pos) {
        return this.blocked.get(pos.asLong()) > this.level.getGameTime();
    }

    public void block(final @NotNull BlockPos pos) {
        this.blocked.put(pos.asLong(), this.level.getGameTime() + BLOCK_TICKS);
    }

    /** False when no path leads there. A task asks again while it walks. */
    public boolean moveNear(final @NotNull BlockPos pos) {
        final Vec3 center = Vec3.atCenterOf(pos);
        return !this.canFindPath()
                || this.robot
                        .getNavigation()
                        .moveTo(center.x, center.y, center.z, 1, WORK_SPEED);
    }

    public boolean moveTo(final @NotNull Entity entity) {
        return !this.canFindPath() || this.robot.getNavigation().moveTo(entity, 1, WORK_SPEED);
    }

    /**
     * Off the ground the game finds no path to anywhere (GroundPathNavigation.canUpdatePath), which
     * says nothing about the spot.
     */
    private boolean canFindPath() {
        return this.robot.onGround() || this.robot.isInLiquid();
    }

    public boolean isNear(final @NotNull BlockPos pos) {
        return pos.distToCenterSqr(this.robot.position()) <= REACH_SQR;
    }

    public void requestPress(final @NotNull BlockPos pos) {
        if (this.pressCooldown.get(pos.asLong()) <= this.level.getGameTime()) {
            this.pendingPress = pos;
        }
    }

    public @Nullable BlockPos takePendingPress() {
        final BlockPos pos = this.pendingPress;
        this.pendingPress = null;
        if (pos != null) {
            this.pressCooldown.put(pos.asLong(), this.level.getGameTime() + PRESS_COOLDOWN_TICKS);
        }
        return pos;
    }

    /** The nearest destination chest that already holds this stack's item, or null. */
    public @Nullable ContainerTarget matchingDestination(
            final @NotNull ItemStack stack, final @NotNull List<ContainerTarget> containers) {
        return this.nearest(
                containers,
                target ->
                        SortingRules.matches(stack, target.container())
                                && this.accepts(target, stack));
    }

    /** The nearest destination chest with room for the stack, used when no chest matches it. */
    public @Nullable ContainerTarget stashDestination(
            final @NotNull ItemStack stack, final @NotNull List<ContainerTarget> containers) {
        return this.nearest(containers, target -> this.accepts(target, stack));
    }

    private boolean accepts(final ContainerTarget target, final ItemStack stack) {
        return !target.input()
                && !this.isBlocked(target.pos())
                && SortingRules.capacity(stack, target.container()) > 0;
    }

    public @Nullable ContainerTarget nearest(
            final @NotNull List<ContainerTarget> containers,
            final @NotNull Predicate<ContainerTarget> filter) {
        ContainerTarget best = null;
        double bestDistance = Double.MAX_VALUE;
        for (final ContainerTarget target : containers) {
            if (!filter.test(target)) {
                continue;
            }
            final double distance = target.pos().distToCenterSqr(this.robot.position());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = target;
            }
        }
        return best;
    }
}
