package io.github.brainage04.robobuddy.robot.goal;

import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.work.DeliverTask;
import io.github.brainage04.robobuddy.robot.work.FetchTask;
import io.github.brainage04.robobuddy.robot.work.HarvestTask;
import io.github.brainage04.robobuddy.robot.work.PickupTask;
import io.github.brainage04.robobuddy.robot.work.PressTask;
import io.github.brainage04.robobuddy.robot.work.WorkContext;
import io.github.brainage04.robobuddy.robot.work.WorkTask;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jetbrains.annotations.Nullable;

/**
 * Runs one work task at a time in WORK mode: deliver the pouch, press a switch, harvest, pick up
 * items, fetch from an input container. The cooldown between tasks is {@value #TASK_COOLDOWN_TICKS}
 * ticks and {@value #IDLE_SCAN_TICKS} ticks when nothing is to do; the vanilla Copper Golem waits
 * 60 to 100 ticks between trips (CopperGolem constructor, TRANSPORT_ITEMS_COOLDOWN_TICKS).
 */
public final class RobotWorkGoal extends Goal {
    private static final int TASK_COOLDOWN_TICKS = 6;
    private static final int IDLE_SCAN_TICKS = 20;

    private final RobotEntity robot;
    private @Nullable WorkContext context;
    private List<WorkTask> tasks = List.of();
    private @Nullable WorkTask running;
    private int cooldown;
    private int debugCalls;

    public RobotWorkGoal(final RobotEntity robot) {
        this.robot = robot;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private WorkContext context() {
        if (this.context == null) {
            final WorkContext created =
                    new WorkContext(this.robot, (ServerLevel) this.robot.level());
            this.context = created;
            this.tasks =
                    List.of(
                            new DeliverTask(created),
                            new PressTask(created),
                            new HarvestTask(created),
                            new PickupTask(created),
                            new FetchTask(created));
        }
        return this.context;
    }

    @Override
    public boolean canUse() {
        if (++this.debugCalls % 10 == 0) {
            io.github.brainage04.robobuddy.RoboBuddy.LOGGER.info(
                    "DEBUGWORK canUse working {} sit {} target {}",
                    this.robot.isWorking(),
                    this.robot.isOrderedToSit(),
                    this.robot.getTarget());
        }
        if (!this.robot.isWorking()
                || this.robot.isOrderedToSit()
                || this.robot.getTarget() != null) {
            return false;
        }
        if (--this.cooldown > 0) {
            return false;
        }
        this.context();
        for (final WorkTask task : this.tasks) {
            final boolean started = task.start();
            io.github.brainage04.robobuddy.RoboBuddy.LOGGER.info(
                    "DEBUGWORK {} started {}", task.getClass().getSimpleName(), started);
            if (started) {
                this.running = task;
                return true;
            }
        }
        this.cooldown = IDLE_SCAN_TICKS;
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.running != null
                && this.robot.isWorking()
                && !this.robot.isOrderedToSit()
                && this.robot.getTarget() == null;
    }

    @Override
    public void tick() {
        final WorkTask task = this.running;
        if (task == null) {
            return;
        }
        this.robot.markWorking();
        if (task.tick()) {
            task.stop();
            this.running = null;
            this.cooldown = TASK_COOLDOWN_TICKS;
        }
    }

    @Override
    public void stop() {
        if (this.running != null) {
            this.running.stop();
            this.running = null;
        }
        this.robot.getNavigation().stop();
    }
}
