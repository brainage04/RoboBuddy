package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Presses a button or pulls a lever near a chest it just filled, to trigger redstone contraptions.
 */
public final class PressTask extends WorkTask {
    private static final int REPATH_TICKS = 10;
    private static final int MAX_TICKS = 200;
    private static final int PRESS_DELAY_TICKS = 5;

    private @Nullable BlockPos target;
    private int ticks;
    private int pressTicks;

    public PressTask(final WorkContext context) {
        super(context);
    }

    @Override
    public boolean start() {
        this.target = this.context.takePendingPress();
        this.ticks = 0;
        this.pressTicks = 0;
        if (this.target == null) {
            return false;
        }
        return this.context.moveNear(this.target) || this.context.isNear(this.target);
    }

    @Override
    public boolean tick() {
        final BlockPos pos = this.target;
        if (pos == null || ++this.ticks > MAX_TICKS) {
            return true;
        }
        if (!this.context.isNear(pos)) {
            return this.ticks % REPATH_TICKS == 0 && !this.context.moveNear(pos);
        }
        this.context.robot.getNavigation().stop();
        if (this.pressTicks == 0) {
            this.context.robot.triggerAction(EnumRobotAction.PRESS);
        }
        if (++this.pressTicks < PRESS_DELAY_TICKS) {
            return false;
        }
        final BlockState state = this.context.level.getBlockState(pos);
        if (state.getBlock() instanceof ButtonBlock button) {
            button.press(state, this.context.level, pos, null);
        } else if (state.getBlock() instanceof LeverBlock lever) {
            lever.pull(state, this.context.level, pos, null);
        }
        return true;
    }
}
