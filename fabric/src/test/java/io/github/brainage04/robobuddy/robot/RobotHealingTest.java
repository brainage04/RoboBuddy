package io.github.brainage04.robobuddy.robot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class RobotHealingTest {
    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyOreIngotAndGemHeals() {
        final Item[] healing = {
            Items.RAW_IRON,
            Items.RAW_COPPER,
            Items.RAW_GOLD,
            Items.IRON_INGOT,
            Items.COPPER_INGOT,
            Items.GOLD_INGOT,
            Items.REDSTONE,
            Items.LAPIS_LAZULI,
            Items.EMERALD,
            Items.DIAMOND,
            Items.NETHERITE_SCRAP,
            Items.NETHERITE_INGOT
        };
        for (final Item item : healing) {
            assertTrue(RobotHealing.amount(new ItemStack(item)) > 0.0F, item + " must heal");
        }
    }

    @Test
    void smeltedHealsMoreThanRaw() {
        assertTrue(
                RobotHealing.amount(new ItemStack(Items.IRON_INGOT))
                        > RobotHealing.amount(new ItemStack(Items.RAW_IRON)));
        assertTrue(
                RobotHealing.amount(new ItemStack(Items.COPPER_INGOT))
                        > RobotHealing.amount(new ItemStack(Items.RAW_COPPER)));
        assertTrue(
                RobotHealing.amount(new ItemStack(Items.GOLD_INGOT))
                        > RobotHealing.amount(new ItemStack(Items.RAW_GOLD)));
        assertTrue(
                RobotHealing.amount(new ItemStack(Items.NETHERITE_INGOT))
                        > RobotHealing.amount(new ItemStack(Items.DIAMOND)));
    }

    @Test
    void foodAndBlocksDoNotHeal() {
        assertEquals(0.0F, RobotHealing.amount(new ItemStack(Items.APPLE)));
        assertEquals(0.0F, RobotHealing.amount(new ItemStack(Items.DIRT)));
        assertEquals(0.0F, RobotHealing.amount(ItemStack.EMPTY));
    }
}
