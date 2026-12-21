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
    public void actionBarNamesTheCompanion(final GameTestHelper helper) {
        RoboBuddyGameTests.actionBarNamesTheCompanion(helper);
    }

    @GameTest(maxTicks = 100)
    public void coreOnAnotherBlockExplainsAssembly(final GameTestHelper helper) {
        RoboBuddyGameTests.coreOnAnotherBlockExplainsAssembly(helper);
    }

    @GameTest(maxTicks = 100)
    public void soundEventsMapToSubtitledVanillaSounds(final GameTestHelper helper) {
        RoboBuddyGameTests.soundEventsMapToSubtitledVanillaSounds(helper);
    }

    @GameTest(maxTicks = 200)
    public void hurtCompanionLooksAndSoundsDistressed(final GameTestHelper helper) {
        RoboBuddyGameTests.hurtCompanionLooksAndSoundsDistressed(helper);
    }

    @GameTest(maxTicks = 100)
    public void dyesTintTheCompanionAndPersist(final GameTestHelper helper) {
        RoboBuddyGameTests.dyesTintTheCompanionAndPersist(helper);
    }

    @GameTest(maxTicks = 100)
    public void dyeSurvivesDeathRepairAndReassembly(final GameTestHelper helper) {
        RoboBuddyGameTests.dyeSurvivesDeathRepairAndReassembly(helper);
    }

    @GameTest(maxTicks = 200)
    public void dispenserAssemblesAFacingChassis(final GameTestHelper helper) {
        RoboBuddyGameTests.dispenserAssemblesAFacingChassis(helper);
    }

    @GameTest(maxTicks = 200)
    public void dispenserAssemblesOnTopOfAChassis(final GameTestHelper helper) {
        RoboBuddyGameTests.dispenserAssemblesOnTopOfAChassis(helper);
    }

    @GameTest(maxTicks = 200)
    public void dispenserDropsACoreWithoutAChassis(final GameTestHelper helper) {
        RoboBuddyGameTests.dispenserDropsACoreWithoutAChassis(helper);
    }

    @GameTest(maxTicks = 100)
    public void nameTagAndLeadWorkLikeOnOtherMobs(final GameTestHelper helper) {
        RoboBuddyGameTests.nameTagAndLeadWorkLikeOnOtherMobs(helper);
    }

    @GameTest(maxTicks = 300)
    public void companionBoardsBoatsAndStopsWorkingWhileRiding(final GameTestHelper helper) {
        RoboBuddyGameTests.companionBoardsBoatsAndStopsWorkingWhileRiding(helper);
    }

    @GameTest(maxTicks = 100)
    public void companionRidesMinecarts(final GameTestHelper helper) {
        RoboBuddyGameTests.companionRidesMinecarts(helper);
    }

    @GameTest(maxTicks = 300)
    public void sculkSensorsHearTheCompanionEat(final GameTestHelper helper) {
        RoboBuddyGameTests.sculkSensorsHearTheCompanionEat(helper);
    }

    @GameTest(maxTicks = 100)
    public void progressionAdvancementsAndStatsAreAwarded(final GameTestHelper helper) {
        RoboBuddyGameTests.progressionAdvancementsAndStatsAreAwarded(helper);
    }

    @GameTest(maxTicks = 400)
    public void workRewardsTheOwner(final GameTestHelper helper) {
        RoboBuddyGameTests.workRewardsTheOwner(helper);
    }

    @GameTest(maxTicks = 400)
    public void pressesLeverAfterDelivery(final GameTestHelper helper) {
        RoboBuddyGameTests.pressesLeverAfterDelivery(helper);
    }

    @GameTest(maxTicks = 100)
    public void fetchEndsWhenTheChestVanishesBeforeOpening(final GameTestHelper helper) {
        RoboBuddyGameTests.fetchEndsWhenTheChestVanishesBeforeOpening(helper);
    }

    @GameTest(maxTicks = 100)
    public void fetchStopsWhenTheChestVanishesBeforeTheTransfer(final GameTestHelper helper) {
        RoboBuddyGameTests.fetchStopsWhenTheChestVanishesBeforeTheTransfer(helper);
    }

    @GameTest(maxTicks = 100)
    public void fetchTakesOnlyWhatRemainsOfASplitDoubleChest(final GameTestHelper helper) {
        RoboBuddyGameTests.fetchTakesOnlyWhatRemainsOfASplitDoubleChest(helper);
    }

    @GameTest(maxTicks = 100)
    public void pickupBlocksAnUnreachableDropAndMovesOn(final GameTestHelper helper) {
        RoboBuddyGameTests.pickupBlocksAnUnreachableDropAndMovesOn(helper);
    }

    @GameTest(maxTicks = 100)
    public void harvestBlocksAnUnreachableCropAndMovesOn(final GameTestHelper helper) {
        RoboBuddyGameTests.harvestBlocksAnUnreachableCropAndMovesOn(helper);
    }

    @GameTest(maxTicks = 100)
    public void assemblyHonoursBuildAndInteractionPermissions(final GameTestHelper helper) {
        RoboBuddyGameTests.assemblyHonoursBuildAndInteractionPermissions(helper);
    }

    @GameTest(maxTicks = 100)
    public void outpacesCopperGolem(final GameTestHelper helper) {
        RoboBuddyGameTests.outpacesCopperGolem(helper);
    }
}
