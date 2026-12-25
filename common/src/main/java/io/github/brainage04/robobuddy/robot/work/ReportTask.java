package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** When no work is left: presses the button beside a chest it filled, then calls its owner. */
public final class ReportTask extends WorkTask {
    private static final int REPATH_TICKS = 10;
    private static final int MAX_WALK_TICKS = 200;
    private static final int PRESS_DELAY_TICKS = 5;
    private static final int PRESS_TICKS =
            (int) (EnumRobotAction.PRESS.durationSeconds() * SharedConstants.TICKS_PER_SECOND);

    private @Nullable BlockPos button;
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
        this.button = this.context.button();
        this.walkTicks = 0;
        this.pressTicks = 0;
        if (this.button != null
                && !this.context.moveNear(this.button)
                && !this.context.isNear(this.button)) {
            this.button = null;
        }
        return true;
    }

    @Override
    public boolean tick() {
        if (this.button != null && !this.press(this.button)) {
            return false;
        }
        this.context.report();
        return true;
    }

    /** Returns true once the button is pressed, or when no way leads to it. */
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
            final BlockState state = this.context.level.getBlockState(pos);
            if (state.getBlock() instanceof ButtonBlock pressed) {
                pressed.press(state, this.context.level, pos, null);
            }
            this.context.rememberButton(null);
        }
        return this.pressTicks >= PRESS_TICKS;
    }
}
