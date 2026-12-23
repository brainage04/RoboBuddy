package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.registry.ModSounds;
import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.EnumRobotMilestone;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Takes every item that has a matching destination chest out of the nearest input container, up to
 * a whole pouch of full stacks. The vanilla Copper Golem takes at most 16 of one item.
 */
public final class FetchTask extends ContainerTask {
    private List<ContainerTarget> destinations = List.of();

    public FetchTask(final WorkContext context) {
        super(context);
    }

    @Override
    protected @Nullable ContainerTarget choose() {
        final SimpleContainer pouch = this.context.robot.getInventory();
        if (!hasFreeSlot(pouch)) {
            return null;
        }
        final List<ContainerTarget> containers = this.context.containers();
        this.destinations = containers.stream().filter(target -> !target.input()).toList();
        return this.context.nearest(
                containers,
                target ->
                        target.input()
                                && !this.context.isBlocked(target.pos())
                                && this.firstSortable(target.container(), pouch) >= 0);
    }

    @Override
    protected int transfer(final ContainerTarget target) {
        final SimpleContainer pouch = this.context.robot.getInventory();
        final Container source = target.container();
        final Map<BlockPos, SimpleContainer> planned = new HashMap<>();
        int moved = 0;
        for (int slot = 0; slot < source.getContainerSize(); slot++) {
            final ItemStack stack = source.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            final ContainerTarget destination =
                    this.context.matchingDestination(stack, this.destinations);
            if (destination == null) {
                continue;
            }
            final SimpleContainer reserved =
                    planned.computeIfAbsent(
                            destination.pos(), pos -> copyOf(destination.container()));
            final int room = SortingRules.capacity(stack, reserved);
            final ItemStack wanted = stack.copyWithCount(Math.min(stack.getCount(), room));
            if (wanted.isEmpty()) {
                continue;
            }
            final ItemStack rest = pouch.addItem(wanted.copy());
            final int taken = wanted.getCount() - rest.getCount();
            if (taken > 0) {
                SortingRules.insert(reserved, wanted.copyWithCount(taken));
                source.removeItem(slot, taken);
                moved += taken;
            }
        }
        source.setChanged();
        return moved;
    }

    private static SimpleContainer copyOf(final Container container) {
        final SimpleContainer copy = new SimpleContainer(container.getContainerSize());
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            copy.setItem(slot, container.getItem(slot).copy());
        }
        return copy;
    }

    private int firstSortable(final Container source, final SimpleContainer pouch) {
        for (int slot = 0; slot < source.getContainerSize(); slot++) {
            final ItemStack stack = source.getItem(slot);
            if (!stack.isEmpty() && pouch.canAddItem(stack) && this.hasDestination(stack)) {
                return slot;
            }
        }
        return -1;
    }

    private boolean hasDestination(final ItemStack stack) {
        return this.context.matchingDestination(stack, this.destinations) != null;
    }

    private static boolean hasFreeSlot(final SimpleContainer pouch) {
        for (int slot = 0; slot < pouch.getContainerSize(); slot++) {
            if (pouch.getItem(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected EnumRobotAction action() {
        return EnumRobotAction.REACH_CHEST;
    }

    @Override
    protected SoundEvent sound() {
        return ModSounds.PICK_UP;
    }

    @Override
    protected Identifier statistic() {
        return ModStats.ITEMS_FETCHED;
    }

    @Override
    protected EnumRobotMilestone milestone() {
        return EnumRobotMilestone.FETCHED;
    }
}
