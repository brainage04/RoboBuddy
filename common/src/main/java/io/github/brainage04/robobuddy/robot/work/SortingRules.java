package io.github.brainage04.robobuddy.robot.work;

import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Which container wants which stack, and how a stack moves between containers. */
public final class SortingRules {
    /** Item groups that count as a match even when the destination holds a different member. */
    private static final List<TagKey<Item>> GROUP_TAGS =
            List.of(
                    ItemTags.LOGS,
                    ItemTags.PLANKS,
                    ItemTags.WOOL,
                    ItemTags.SAPLINGS,
                    ItemTags.LEAVES,
                    ItemTags.SAND,
                    ItemTags.DIRT,
                    ItemTags.WALLS,
                    ItemTags.BEDS,
                    ItemTags.CANDLES,
                    ItemTags.TERRACOTTA,
                    ItemTags.CONCRETE,
                    ItemTags.SIGNS,
                    ItemTags.SHULKER_BOXES,
                    ItemTags.SWORDS,
                    ItemTags.AXES,
                    ItemTags.PICKAXES,
                    ItemTags.SHOVELS,
                    ItemTags.HOES,
                    ItemTags.HEAD_ARMOR,
                    ItemTags.CHEST_ARMOR,
                    ItemTags.LEG_ARMOR,
                    ItemTags.FOOT_ARMOR,
                    ItemTags.COAL_ORES,
                    ItemTags.COPPER_ORES,
                    ItemTags.IRON_ORES,
                    ItemTags.GOLD_ORES,
                    ItemTags.REDSTONE_ORES,
                    ItemTags.LAPIS_ORES,
                    ItemTags.DIAMOND_ORES,
                    ItemTags.EMERALD_ORES);

    private SortingRules() {}

    /**
     * True when {@code container} already holds the same item as {@code stack} or one of its group.
     */
    public static boolean matches(
            final @NotNull ItemStack stack, final @NotNull Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            final ItemStack held = container.getItem(slot);
            if (!held.isEmpty() && sameGroup(stack, held)) {
                return true;
            }
        }
        return false;
    }

    public static boolean sameGroup(final @NotNull ItemStack a, final @NotNull ItemStack b) {
        if (ItemStack.isSameItem(a, b)) {
            return true;
        }
        for (final TagKey<Item> tag : GROUP_TAGS) {
            if (a.is(tag) && b.is(tag)) {
                return true;
            }
        }
        return false;
    }

    /** How many items of {@code stack} fit into {@code container}. */
    public static int capacity(final @NotNull ItemStack stack, final @NotNull Container container) {
        int room = 0;
        final int limit = Math.min(stack.getMaxStackSize(), container.getMaxStackSize());
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            final ItemStack held = container.getItem(slot);
            if (held.isEmpty()) {
                if (container.canPlaceItem(slot, stack)) {
                    room += limit;
                }
            } else if (ItemStack.isSameItemSameComponents(held, stack)) {
                room += Math.max(0, limit - held.getCount());
            }
        }
        return room;
    }

    /** Moves as much of {@code stack} as fits into {@code container}; returns what is left over. */
    public static @NotNull ItemStack insert(
            final @NotNull Container container, final @NotNull ItemStack stack) {
        final ItemStack rest = stack.copy();
        final int limit = Math.min(rest.getMaxStackSize(), container.getMaxStackSize());
        for (int slot = 0; slot < container.getContainerSize() && !rest.isEmpty(); slot++) {
            final ItemStack held = container.getItem(slot);
            if (!held.isEmpty()
                    && ItemStack.isSameItemSameComponents(held, rest)
                    && held.getCount() < limit) {
                final int moved = Math.min(limit - held.getCount(), rest.getCount());
                held.grow(moved);
                rest.shrink(moved);
            }
        }
        for (int slot = 0; slot < container.getContainerSize() && !rest.isEmpty(); slot++) {
            if (container.getItem(slot).isEmpty() && container.canPlaceItem(slot, rest)) {
                final int moved = Math.min(limit, rest.getCount());
                container.setItem(slot, rest.split(moved));
            }
        }
        container.setChanged();
        return rest;
    }
}
