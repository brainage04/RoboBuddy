package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Empties the pouch into the chests that already hold the same items. */
public final class DeliverTask extends ContainerTask {
    private boolean stash;

    public DeliverTask(final WorkContext context) {
        super(context);
    }

    @Override
    protected @Nullable ContainerTarget choose() {
        final SimpleContainer pouch = this.context.robot.getInventory();
        if (pouch.isEmpty()) {
            return null;
        }
        final List<ContainerTarget> containers = this.context.containers();
        ContainerTarget best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int slot = 0; slot < pouch.getContainerSize(); slot++) {
            final ItemStack stack = pouch.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            final ContainerTarget match = this.context.matchingDestination(stack, containers);
            if (match != null) {
                final double distance = match.pos().distToCenterSqr(this.context.robot.position());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = match;
                }
            }
        }
        this.stash = best == null;
        if (best != null) {
            return best;
        }
        for (int slot = 0; slot < pouch.getContainerSize() && best == null; slot++) {
            final ItemStack stack = pouch.getItem(slot);
            if (!stack.isEmpty()) {
                best = this.context.stashDestination(stack, containers);
            }
        }
        return best;
    }

    @Override
    protected boolean transfer(final ContainerTarget target) {
        final SimpleContainer pouch = this.context.robot.getInventory();
        boolean moved = false;
        for (int slot = 0; slot < pouch.getContainerSize(); slot++) {
            final ItemStack stack = pouch.getItem(slot);
            if (stack.isEmpty()
                    || !(this.stash || SortingRules.matches(stack, target.container()))) {
                continue;
            }
            final ItemStack rest = SortingRules.insert(target.container(), stack);
            moved |= rest.getCount() != stack.getCount();
            pouch.setItem(slot, rest);
        }
        return moved;
    }

    @Override
    protected void finished(final ContainerTarget visited, final boolean moved) {
        if (!moved) {
            return;
        }
        for (final Direction side : Direction.values()) {
            final BlockPos pos = visited.pos().relative(side);
            final BlockState state = this.context.level.getBlockState(pos);
            if ((state.getBlock() instanceof ButtonBlock || state.getBlock() instanceof LeverBlock)
                    && pos.relative(supportDirection(state)).equals(visited.pos())) {
                this.context.requestPress(pos);
                return;
            }
        }
    }

    /** Direction from a button or lever to the block it is mounted on. */
    private static Direction supportDirection(final BlockState state) {
        return switch (state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)) {
            case FLOOR -> Direction.DOWN;
            case CEILING -> Direction.UP;
            case WALL ->
                    state.getValue(FaceAttachedHorizontalDirectionalBlock.FACING).getOpposite();
        };
    }

    @Override
    protected EnumRobotAction action() {
        return EnumRobotAction.DEPOSIT;
    }

    @Override
    protected SoundEvent sound() {
        return SoundEvents.COPPER_GOLEM_ITEM_DROP;
    }
}
