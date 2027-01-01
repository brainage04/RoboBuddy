package io.github.brainage04.robobuddy.item;

import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModTags;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/** Turns a Damaged Robot Core back into a Robot Core that keeps its name, mode and dye. */
public final class RobotCoreRepair {
    /** Ingots one repair takes; the crafting recipe asks for the same count. */
    public static final int MATERIAL_COUNT = 2;

    /** Experience levels an anvil repair costs. */
    public static final int LEVEL_COST = 1;

    private RobotCoreRepair() {}

    public static boolean isDamagedCore(final @NotNull ItemStack stack) {
        return stack.is(ModItems.DAMAGED_ROBOT_CORE);
    }

    public static boolean isRepairMaterial(final @NotNull ItemStack stack) {
        return stack.is(ModTags.ROBOT_REPAIR_MATERIALS) && stack.getCount() >= MATERIAL_COUNT;
    }

    public static @NotNull ItemStack repaired(final @NotNull ItemStack damaged) {
        final ItemStack core = new ItemStack(ModItems.ROBOT_CORE);
        core.set(DataComponents.CUSTOM_NAME, damaged.get(DataComponents.CUSTOM_NAME));
        core.set(ModComponents.ROBOT_MODE, damaged.get(ModComponents.ROBOT_MODE));
        core.set(ModComponents.ROBOT_DYE, damaged.get(ModComponents.ROBOT_DYE));
        return core;
    }
}
