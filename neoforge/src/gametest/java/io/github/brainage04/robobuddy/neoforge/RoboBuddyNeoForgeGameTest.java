package io.github.brainage04.robobuddy.neoforge;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.RoboBuddyGameTests;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Runs the shared GameTests on NeoForge. Each function needs a matching {@code
 * data/robobuddy/test_instance/<name>.json} in this source set's resources.
 */
@EventBusSubscriber(modid = RoboBuddy.MOD_ID)
public final class RoboBuddyNeoForgeGameTest {
    private RoboBuddyNeoForgeGameTest() {}

    @SubscribeEvent
    public static void registerFunctions(final RegisterEvent event) {
        event.register(
                Registries.TEST_FUNCTION,
                helper -> {
                    helper.register(
                            RoboBuddy.id("robot_core_crafting"),
                            RoboBuddyGameTests::robotCoreCrafting);
                    helper.register(
                            RoboBuddy.id("assembly_on_chassis"),
                            RoboBuddyGameTests::assemblyOnChassis);
                    helper.register(
                            RoboBuddy.id("core_on_plain_block_does_nothing"),
                            RoboBuddyGameTests::coreOnPlainBlockDoesNothing);
                    helper.register(
                            RoboBuddy.id("assembly_by_using_core"),
                            RoboBuddyGameTests::assemblyByUsingCore);
                    helper.register(RoboBuddy.id("mode_cycling"), RoboBuddyGameTests::modeCycling);
                    helper.register(
                            RoboBuddy.id("healing_with_ores"), RoboBuddyGameTests::healingWithOres);
                    helper.register(
                            RoboBuddy.id("defends_owner"), RoboBuddyGameTests::defendsOwner);
                    helper.register(
                            RoboBuddy.id("attacks_what_owner_attacks"),
                            RoboBuddyGameTests::attacksWhatOwnerAttacks);
                    helper.register(
                            RoboBuddy.id("creepers_and_owner_safety"),
                            RoboBuddyGameTests::creepersAndOwnerSafety);
                    helper.register(
                            RoboBuddy.id("sorting_rules"), RoboBuddyGameTests::sortingRules);
                    helper.register(
                            RoboBuddy.id("sorts_several_item_types"),
                            RoboBuddyGameTests::sortsSeveralItemTypes);
                    helper.register(
                            RoboBuddy.id("unowned_companion_still_works"),
                            RoboBuddyGameTests::unownedCompanionStillWorks);
                    helper.register(
                            RoboBuddy.id("wild_companion_can_be_claimed"),
                            RoboBuddyGameTests::wildCompanionCanBeClaimed);
                    helper.register(
                            RoboBuddy.id("fetch_stops_at_destination_capacity"),
                            RoboBuddyGameTests::fetchStopsAtDestinationCapacity);
                    helper.register(
                            RoboBuddy.id("collects_and_stashes_drops"),
                            RoboBuddyGameTests::collectsAndStashesDrops);
                    helper.register(
                            RoboBuddy.id("harvests_and_replants"),
                            RoboBuddyGameTests::harvestsAndReplants);
                    helper.register(
                            RoboBuddy.id("replanting_spends_a_seed"),
                            RoboBuddyGameTests::replantingSpendsASeed);
                    helper.register(
                            RoboBuddy.id("core_refuses_plain_placement"),
                            RoboBuddyGameTests::coreRefusesPlainPlacement);
                    helper.register(
                            RoboBuddy.id("presses_button_after_delivery"),
                            RoboBuddyGameTests::pressesButtonAfterDelivery);
                    helper.register(
                            RoboBuddy.id("presses_button_beside_double_chest_half"),
                            RoboBuddyGameTests::pressesButtonBesideDoubleChestHalf);
                    helper.register(
                            RoboBuddy.id("ignores_work_outside_work_mode"),
                            RoboBuddyGameTests::ignoresWorkOutsideWorkMode);
                    helper.register(
                            RoboBuddy.id("death_drops_damaged_core"),
                            RoboBuddyGameTests::deathDropsDamagedCore);
                    helper.register(
                            RoboBuddy.id("void_kill_gives_core_to_owner"),
                            RoboBuddyGameTests::voidKillGivesCoreToOwner);
                    helper.register(
                            RoboBuddy.id("repairs_damaged_core"),
                            RoboBuddyGameTests::repairsDamagedCore);
                    helper.register(
                            RoboBuddy.id("emotion_transitions"),
                            RoboBuddyGameTests::emotionTransitions);
                    helper.register(
                            RoboBuddy.id("stays_and_sleeps"), RoboBuddyGameTests::staysAndSleeps);
                    helper.register(
                            RoboBuddy.id("outpaces_copper_golem"),
                            RoboBuddyGameTests::outpacesCopperGolem);
                });
    }
}
