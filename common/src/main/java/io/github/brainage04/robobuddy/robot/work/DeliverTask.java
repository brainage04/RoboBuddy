package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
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
        if (this.pressSwitchNextTo(visited.pos())) {
            return;
        }
        final BlockState state = this.context.level.getBlockState(visited.pos());
        if (state.getBlock() instanceof ChestBlock
                && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            this.pressSwitchNextTo(ChestBlock.getConnectedBlockPos(visited.pos(), state));
        }
    }

    /** A chest has no sturdy face, so a switch can only sit beside it on a neighbouring block. */
    private boolean pressSwitchNextTo(final BlockPos chest) {
        for (final Direction side : Direction.values()) {
            final BlockPos pos = chest.relative(side);
            final Block block = this.context.level.getBlockState(pos).getBlock();
            if (block instanceof ButtonBlock || block instanceof LeverBlock) {
                this.context.requestPress(pos);
                return true;
            }
        }
        return false;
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
