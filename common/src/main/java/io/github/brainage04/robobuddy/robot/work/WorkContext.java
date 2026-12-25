package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.RobotEntity;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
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

    /** A field that ripens crop by crop would otherwise call the owner after every one. */
    private static final int REPORT_INTERVAL_TICKS = SharedConstants.TICKS_PER_MINUTE;

    public final RobotEntity robot;
    public final ServerLevel level;
    private final Long2LongOpenHashMap blocked = new Long2LongOpenHashMap();
    private @Nullable BlockPos button;
    private int itemsSorted;
    private int cropsHarvested;
    private long nextReport;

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
                || this.robot.getNavigation().moveTo(center.x, center.y, center.z, 1, WORK_SPEED);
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

    /** Starts counting again, when the owner puts the companion to work. */
    public void beginShift() {
        this.itemsSorted = 0;
        this.cropsHarvested = 0;
        this.button = null;
        this.nextReport = 0L;
    }

    public void countSorted(final int items) {
        this.itemsSorted += items;
    }

    public void countHarvest() {
        this.cropsHarvested++;
    }

    /** The button to press when all work is done, or null for none. */
    public @Nullable BlockPos button() {
        return this.button;
    }

    public void rememberButton(final @Nullable BlockPos pos) {
        this.button = pos;
    }

    public boolean isReportDue() {
        return (this.itemsSorted > 0 || this.cropsHarvested > 0)
                && this.level.getGameTime() >= this.nextReport;
    }

    /** Calls the owner with what was done since the last report. */
    public void report() {
        this.robot.reportDone(this.itemsSorted, this.cropsHarvested);
        this.beginShift();
        this.nextReport = this.level.getGameTime() + REPORT_INTERVAL_TICKS;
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

    /**
     * Where a stack goes that no chest matches: the nearest empty chest, or else the nearest one
     * with room.
     */
    public @Nullable ContainerTarget stashDestination(
            final @NotNull ItemStack stack, final @NotNull List<ContainerTarget> containers) {
        final ContainerTarget empty =
                this.nearest(
                        containers,
                        target -> target.container().isEmpty() && this.accepts(target, stack));
        return empty != null
                ? empty
                : this.nearest(containers, target -> this.accepts(target, stack));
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
