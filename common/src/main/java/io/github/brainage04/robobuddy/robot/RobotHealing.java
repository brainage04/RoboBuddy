package io.github.brainage04.robobuddy.robot;

import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Ores, ingots and gems the companion absorbs to heal, and the health each one restores. */
public final class RobotHealing {
    private static final Map<Item, Float> HEAL_AMOUNTS =
            Map.ofEntries(
                    Map.entry(Items.REDSTONE, 2.0F),
                    Map.entry(Items.LAPIS_LAZULI, 2.0F),
                    Map.entry(Items.AMETHYST_SHARD, 3.0F),
                    Map.entry(Items.RAW_COPPER, 3.0F),
                    Map.entry(Items.RAW_IRON, 4.0F),
                    Map.entry(Items.RAW_GOLD, 4.0F),
                    Map.entry(Items.COPPER_INGOT, 5.0F),
                    Map.entry(Items.IRON_INGOT, 6.0F),
                    Map.entry(Items.GOLD_INGOT, 6.0F),
                    Map.entry(Items.EMERALD, 8.0F),
                    Map.entry(Items.NETHERITE_SCRAP, 8.0F),
                    Map.entry(Items.DIAMOND, 12.0F),
                    Map.entry(Items.NETHERITE_INGOT, 20.0F));

    private RobotHealing() {}

    /** Health restored by one item of {@code stack}, or 0 when the companion cannot absorb it. */
    public static float amount(final ItemStack stack) {
        return HEAL_AMOUNTS.getOrDefault(stack.getItem(), 0.0F);
    }
}
