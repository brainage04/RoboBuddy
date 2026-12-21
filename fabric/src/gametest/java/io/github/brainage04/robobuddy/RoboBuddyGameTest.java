package io.github.brainage04.robobuddy;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public class RoboBuddyGameTest {
    @GameTest(maxTicks = 100)
    public void robotCoreCrafting(final GameTestHelper helper) {
        RoboBuddyGameTests.robotCoreCrafting(helper);
    }

    @GameTest(maxTicks = 100)
    public void assemblyOnChassis(final GameTestHelper helper) {
        RoboBuddyGameTests.assemblyOnChassis(helper);
    }

    @GameTest(maxTicks = 100)
    public void coreOnPlainBlockDoesNothing(final GameTestHelper helper) {
        RoboBuddyGameTests.coreOnPlainBlockDoesNothing(helper);
    }

    @GameTest(maxTicks = 100)
    public void assemblyByUsingCore(final GameTestHelper helper) {
        RoboBuddyGameTests.assemblyByUsingCore(helper);
    }

    @GameTest(maxTicks = 100)
    public void modeCycling(final GameTestHelper helper) {
        RoboBuddyGameTests.modeCycling(helper);
    }

    @GameTest(maxTicks = 100)
    public void healingWithOres(final GameTestHelper helper) {
        RoboBuddyGameTests.healingWithOres(helper);
    }

    @GameTest(maxTicks = 300)
    public void defendsOwner(final GameTestHelper helper) {
        RoboBuddyGameTests.defendsOwner(helper);
    }

    @GameTest(maxTicks = 300)
    public void attacksWhatOwnerAttacks(final GameTestHelper helper) {
        RoboBuddyGameTests.attacksWhatOwnerAttacks(helper);
    }

    @GameTest(maxTicks = 100)
    public void creepersAndOwnerSafety(final GameTestHelper helper) {
        RoboBuddyGameTests.creepersAndOwnerSafety(helper);
    }

    @GameTest(maxTicks = 100)
    public void sortingRules(final GameTestHelper helper) {
        RoboBuddyGameTests.sortingRules(helper);
    }

    @GameTest(maxTicks = 400)
    public void sortsSeveralItemTypes(final GameTestHelper helper) {
        RoboBuddyGameTests.sortsSeveralItemTypes(helper);
    }

    @GameTest(maxTicks = 400)
    public void unownedCompanionStillWorks(final GameTestHelper helper) {
        RoboBuddyGameTests.unownedCompanionStillWorks(helper);
    }

    @GameTest(maxTicks = 100)
    public void wildCompanionCanBeClaimed(final GameTestHelper helper) {
        RoboBuddyGameTests.wildCompanionCanBeClaimed(helper);
    }

    @GameTest(maxTicks = 400)
    public void fetchStopsAtDestinationCapacity(final GameTestHelper helper) {
        RoboBuddyGameTests.fetchStopsAtDestinationCapacity(helper);
    }

    @GameTest(maxTicks = 400)
    public void collectsAndStashesDrops(final GameTestHelper helper) {
        RoboBuddyGameTests.collectsAndStashesDrops(helper);
    }

    @GameTest(maxTicks = 300)
    public void harvestsAndReplants(final GameTestHelper helper) {
        RoboBuddyGameTests.harvestsAndReplants(helper);
    }

    @GameTest
    public void replantingSpendsASeed(final GameTestHelper helper) {
        RoboBuddyGameTests.replantingSpendsASeed(helper);
    }

    @GameTest
    public void coreRefusesPlainPlacement(final GameTestHelper helper) {
        RoboBuddyGameTests.coreRefusesPlainPlacement(helper);
    }

    @GameTest(maxTicks = 400)
    public void pressesButtonAfterDelivery(final GameTestHelper helper) {
        RoboBuddyGameTests.pressesButtonAfterDelivery(helper);
    }

    @GameTest(maxTicks = 400)
    public void pressesButtonBesideDoubleChestHalf(final GameTestHelper helper) {
        RoboBuddyGameTests.pressesButtonBesideDoubleChestHalf(helper);
    }

    @GameTest(maxTicks = 200)
    public void ignoresWorkOutsideWorkMode(final GameTestHelper helper) {
        RoboBuddyGameTests.ignoresWorkOutsideWorkMode(helper);
    }

    @GameTest(maxTicks = 100)
    public void deathDropsDamagedCore(final GameTestHelper helper) {
        RoboBuddyGameTests.deathDropsDamagedCore(helper);
    }

    @GameTest(maxTicks = 100)
    public void voidKillGivesCoreToOwner(final GameTestHelper helper) {
        RoboBuddyGameTests.voidKillGivesCoreToOwner(helper);
    }

    @GameTest(maxTicks = 100)
    public void repairsDamagedCore(final GameTestHelper helper) {
        RoboBuddyGameTests.repairsDamagedCore(helper);
    }

    @GameTest(maxTicks = 300)
    public void emotionTransitions(final GameTestHelper helper) {
        RoboBuddyGameTests.emotionTransitions(helper);
    }

    @GameTest(maxTicks = 300)
    public void staysAndSleeps(final GameTestHelper helper) {
        RoboBuddyGameTests.staysAndSleeps(helper);
    }

    @GameTest(maxTicks = 100)
    public void outpacesCopperGolem(final GameTestHelper helper) {
        RoboBuddyGameTests.outpacesCopperGolem(helper);
    }
}
