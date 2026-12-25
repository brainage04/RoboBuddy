package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * When no work is left: presses the button beside a chest it filled, or flicks the lever there on
 * and off again, then calls its owner.
 */
public final class ReportTask extends WorkTask {
    private static final int REPATH_TICKS = 10;
    private static final int MAX_WALK_TICKS = 200;
    private static final int PRESS_DELAY_TICKS = 5;
    private static final int PRESS_TICKS =
            (int) (EnumRobotAction.PRESS.durationSeconds() * SharedConstants.TICKS_PER_SECOND);

    /** A lever stays flicked as long as a stone button stays pressed (26.3 Blocks.java:2054). */
    private static final int LEVER_TICKS = 20;

    private @Nullable BlockPos target;
    private @Nullable BlockPos flicked;
    private boolean powerBefore;
    private int walkTicks;
    private int pressTicks;

    public ReportTask(final WorkContext context) {
        super(context);
    }

    @Override
    public boolean start() {
        if (!this.context.isReportDue()) {
            return false;
        }
        this.target = this.context.doneSwitch();
        this.walkTicks = 0;
        this.pressTicks = 0;
        if (this.target != null
                && !this.context.moveNear(this.target)
                && !this.context.isNear(this.target)) {
            this.target = null;
        }
        return true;
    }

    @Override
    public boolean tick() {
        if (this.target != null && !this.press(this.target)) {
            return false;
        }
        this.context.report();
        return true;
    }

    /** Whoever calls the companion away in the middle does not leave the lever flicked. */
    @Override
    public void stop() {
        this.flickBack();
    }

    static boolean isSwitch(final BlockState state) {
        return state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof LeverBlock;
    }

    /** Returns true once the switch is used, or when no way leads to it. */
    private boolean press(final BlockPos pos) {
        if (this.pressTicks == 0 && !this.context.isNear(pos)) {
            return ++this.walkTicks > MAX_WALK_TICKS
                    || this.walkTicks % REPATH_TICKS == 0 && !this.context.moveNear(pos);
        }
        this.context.robot.getNavigation().stop();
        this.pressTicks++;
        if (this.pressTicks == 1) {
            this.context.robot.triggerAction(EnumRobotAction.PRESS);
        }
        if (this.pressTicks == PRESS_DELAY_TICKS) {
            this.use(pos);
            this.context.rememberSwitch(null);
        }
        if (this.flicked == null) {
            return this.pressTicks >= PRESS_TICKS;
        }
        if (this.pressTicks == LEVER_TICKS + 1) {
            this.context.robot.triggerAction(EnumRobotAction.PRESS);
        }
        if (this.pressTicks == LEVER_TICKS + PRESS_DELAY_TICKS) {
            this.flickBack();
            this.pressTicks = PRESS_DELAY_TICKS;
        }
        return false;
    }

    private void use(final BlockPos pos) {
        final BlockState state = this.context.level.getBlockState(pos);
        if (state.getBlock() instanceof ButtonBlock button) {
            button.press(state, this.context.level, pos, null);
        } else if (state.getBlock() instanceof LeverBlock lever) {
            this.flicked = pos;
            this.powerBefore = state.getValue(LeverBlock.POWERED);
            lever.pull(state, this.context.level, pos, null);
        }
    }

    private void flickBack() {
        if (this.flicked == null) {
            return;
        }
        final BlockState state = this.context.level.getBlockState(this.flicked);
        if (state.getBlock() instanceof LeverBlock lever
                && state.getValue(LeverBlock.POWERED) != this.powerBefore) {
            lever.pull(state, this.context.level, this.flicked, null);
        }
        this.flicked = null;
    }
}
