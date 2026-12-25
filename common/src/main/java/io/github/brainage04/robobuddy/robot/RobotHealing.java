package io.github.brainage04.robobuddy.robot;

import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Ores, ingots and gems the companion absorbs to heal, and the health each one restores. */
public final class RobotHealing {
    private static final float RAW_COPPER = 3.0F;
    private static final float RAW_IRON = 4.0F;
    private static final float RAW_GOLD = 4.0F;

    /** What an ingot restores for each point of its raw ore. */
    private static final float SMELTED_MULTIPLIER = 1.5F;

    private static final Map<Item, Float> HEAL_AMOUNTS =
            Map.ofEntries(
                    Map.entry(Items.REDSTONE, 2.0F),
                    Map.entry(Items.LAPIS_LAZULI, 2.0F),
                    Map.entry(Items.AMETHYST_SHARD, 3.0F),
                    Map.entry(Items.RAW_COPPER, RAW_COPPER),
                    Map.entry(Items.RAW_IRON, RAW_IRON),
                    Map.entry(Items.RAW_GOLD, RAW_GOLD),
                    Map.entry(Items.COPPER_INGOT, RAW_COPPER * SMELTED_MULTIPLIER),
                    Map.entry(Items.IRON_INGOT, RAW_IRON * SMELTED_MULTIPLIER),
                    Map.entry(Items.GOLD_INGOT, RAW_GOLD * SMELTED_MULTIPLIER),
                    Map.entry(Items.EMERALD, 8.0F),
                    Map.entry(Items.NETHERITE_SCRAP, 8.0F),
                    Map.entry(Items.DIAMOND, 12.0F),
                    Map.entry(Items.NETHERITE_INGOT, 20.0F));

    private RobotHealing() {}

    /** Health restored by one {@code item}, or 0 when the companion cannot absorb it. */
    public static float amount(final Item item) {
        return HEAL_AMOUNTS.getOrDefault(item, 0.0F);
    }
}
