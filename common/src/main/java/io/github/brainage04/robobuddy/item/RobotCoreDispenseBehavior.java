package io.github.brainage04.robobuddy.item;

import io.github.brainage04.robobuddy.robot.RobotAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A dispenser that faces a chassis block, or the air above one, assembles a companion nobody owns.
 * Everywhere else the core is dropped like any other item.
 */
public final class RobotCoreDispenseBehavior extends DefaultDispenseItemBehavior {
    @Override
    protected @NotNull ItemStack execute(
            final @NotNull BlockSource source, final @NotNull ItemStack dispensed) {
        final ServerLevel level = source.level();
        final Direction direction = source.state().getValue(DispenserBlock.FACING);
        final BlockPos chassis = chassisAhead(level, source.pos().relative(direction));
        if (chassis != null
                && RobotAssembly.assemble(
                        level, chassis, robotFacing(direction), null, dispensed)) {
            dispensed.shrink(1);
            return dispensed;
        }
        return super.execute(source, dispensed);
    }

    /** The chassis the core would assemble on when it is dispensed into {@code front}. */
    private static @Nullable BlockPos chassisAhead(final ServerLevel level, final BlockPos front) {
        if (RobotAssembly.isChassis(level.getBlockState(front))) {
            return hasRoomAbove(level, front) ? front : null;
        }
        final BlockPos below = front.below();
        if (level.getBlockState(front).canBeReplaced()
                && RobotAssembly.isChassis(level.getBlockState(below))) {
            return below;
        }
        return null;
    }

    private static boolean hasRoomAbove(final ServerLevel level, final BlockPos chassis) {
        final BlockState above = level.getBlockState(chassis.above());
        return above.canBeReplaced();
    }

    /** The companion turns to face the dispenser, as it faces a player who places the core. */
    private static @NotNull Direction robotFacing(final @NotNull Direction dispensing) {
        return dispensing.getAxis().isHorizontal() ? dispensing.getOpposite() : Direction.NORTH;
    }
}
