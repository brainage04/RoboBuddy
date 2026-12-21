package io.github.brainage04.robobuddy.robot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.robobuddy.robot.work.SortingRules;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class SortingRulesTest {
    private static final int SLOTS = 3;
    private static final int STACK = 64;

    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void matchesSameItemAndSameTagGroup() {
        final SimpleContainer chest = new SimpleContainer(SLOTS);
        chest.setItem(0, new ItemStack(Items.OAK_PLANKS));
        assertTrue(SortingRules.matches(new ItemStack(Items.OAK_PLANKS), chest));
        assertTrue(
                SortingRules.matches(new ItemStack(Items.BIRCH_PLANKS), chest),
                "planks share the planks tag");
        assertFalse(SortingRules.matches(new ItemStack(Items.COBBLESTONE), chest));
        assertFalse(SortingRules.matches(new ItemStack(Items.OAK_PLANKS), new SimpleContainer(SLOTS)));
    }

    @Test
    void capacityCountsPartialAndEmptySlots() {
        final SimpleContainer chest = new SimpleContainer(SLOTS);
        chest.setItem(0, new ItemStack(Items.COBBLESTONE, STACK - 4));
        chest.setItem(1, new ItemStack(Items.DIAMOND));
        assertEquals(4 + STACK, SortingRules.capacity(new ItemStack(Items.COBBLESTONE), chest));
    }

    @Test
    void insertMergesThenFillsEmptySlotsAndReturnsTheRest() {
        final SimpleContainer chest = new SimpleContainer(2);
        chest.setItem(0, new ItemStack(Items.COBBLESTONE, STACK - 10));
        final ItemStack rest = SortingRules.insert(chest, new ItemStack(Items.COBBLESTONE, STACK));
        assertEquals(STACK, chest.getItem(0).getCount());
        assertEquals(STACK - 10, chest.getItem(1).getCount());
        assertTrue(rest.isEmpty());

        final ItemStack leftover = SortingRules.insert(chest, new ItemStack(Items.COBBLESTONE, 20));
        assertEquals(20 - 10, leftover.getCount(), "only the 10 free spaces are filled");
    }
}
