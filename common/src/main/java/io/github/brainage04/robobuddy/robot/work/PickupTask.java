package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.registry.ModSounds;
import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** Collects a dropped item into the pouch when a chest in the work area can take it. */
public final class PickupTask extends WorkTask {
    private static final double PICKUP_DISTANCE_SQR = 4.0;
    private static final int REPATH_TICKS = 10;
    private static final int MAX_TICKS = 300;

    private @Nullable ItemEntity target;
    private int ticks;

    public PickupTask(final WorkContext context) {
        super(context);
    }

    @Override
    public boolean start() {
        final RobotEntity robot = this.context.robot;
        final SimpleContainer pouch = robot.getInventory();
        final AABB area =
                new AABB(this.context.center())
                        .inflate(
                                RobotEntity.WORK_RADIUS,
                                RobotEntity.WORK_RADIUS_VERTICAL,
                                RobotEntity.WORK_RADIUS);
        final List<ItemEntity> items =
                this.context.level.getEntitiesOfClass(
                        ItemEntity.class,
                        area,
                        item ->
                                item.isAlive()
                                        && !this.context.isBlocked(item.blockPosition())
                                        && !item.hasPickUpDelay()
                                        && pouch.canAddItem(item.getItem()));
        if (items.isEmpty()) {
            return false;
        }
        final List<ContainerTarget> containers = this.context.containers();
        this.target =
                items.stream()
                        .filter(item -> this.hasDestination(item.getItem(), containers))
                        .min(Comparator.comparingDouble(item -> item.distanceToSqr(robot)))
                        .orElse(null);
        this.ticks = 0;
        if (this.target == null) {
            return false;
        }
        if (!this.walkTo(this.target) && this.target.distanceToSqr(robot) > PICKUP_DISTANCE_SQR) {
            this.context.block(this.target.blockPosition());
            return false;
        }
        return true;
    }

    private boolean hasDestination(final ItemStack stack, final List<ContainerTarget> containers) {
        return this.context.matchingDestination(stack, containers) != null
                || this.context.stashDestination(stack, containers) != null;
    }

    private boolean walkTo(final ItemEntity item) {
        return this.context.robot.getNavigation().moveTo(item, 1, WorkContext.WORK_SPEED);
    }

    @Override
    public boolean tick() {
        final ItemEntity item = this.target;
        if (item == null || !item.isAlive()) {
            return true;
        }
        if (++this.ticks > MAX_TICKS) {
            this.context.block(item.blockPosition());
            return true;
        }
        final RobotEntity robot = this.context.robot;
        if (item.distanceToSqr(robot) <= PICKUP_DISTANCE_SQR) {
            final ItemStack stack = item.getItem();
            final ItemStack rest = robot.getInventory().addItem(stack.copy());
            final int taken = stack.getCount() - rest.getCount();
            if (taken > 0) {
                robot.take(item, taken);
                robot.playSoundAt(ModSounds.PICK_UP, 1.0F);
                robot.gameEvent(GameEvent.ENTITY_ACTION);
                robot.recordAction(ModStats.ITEMS_COLLECTED, taken, null);
            }
            if (rest.isEmpty()) {
                item.discard();
            } else {
                item.setItem(rest);
            }
            return true;
        }
        if (this.ticks % REPATH_TICKS == 0 && !this.walkTo(item)) {
            this.context.block(item.blockPosition());
            return true;
        }
        return false;
    }
}
