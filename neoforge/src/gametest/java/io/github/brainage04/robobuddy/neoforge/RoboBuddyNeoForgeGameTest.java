package io.github.brainage04.robobuddy.neoforge;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.RoboBuddyGameTests;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Runs the shared GameTests on NeoForge, with the time limits of the Fabric ones. */
@EventBusSubscriber(modid = RoboBuddy.MOD_ID)
public final class RoboBuddyNeoForgeGameTest {
    private static final Identifier EMPTY_STRUCTURE =
            Identifier.fromNamespaceAndPath("minecraftmodconventions", "empty");
    private static final Map<Identifier, Test> TESTS = new LinkedHashMap<>();

    static {
        test("robot_core_crafting", 100, RoboBuddyGameTests::robotCoreCrafting);
        test("assembly_on_chassis", 100, RoboBuddyGameTests::assemblyOnChassis);
        test(
                "core_on_plain_block_does_nothing",
                100,
                RoboBuddyGameTests::coreOnPlainBlockDoesNothing);
        test("assembly_by_using_core", 100, RoboBuddyGameTests::assemblyByUsingCore);
        test("mode_cycling", 100, RoboBuddyGameTests::modeCycling);
        test("healing_with_ores", 100, RoboBuddyGameTests::healingWithOres);
        test("defends_owner", 300, RoboBuddyGameTests::defendsOwner);
        test("attacks_what_owner_attacks", 300, RoboBuddyGameTests::attacksWhatOwnerAttacks);
        test("creepers_and_owner_safety", 100, RoboBuddyGameTests::creepersAndOwnerSafety);
        test("sorting_rules", 100, RoboBuddyGameTests::sortingRules);
        test("sorts_several_item_types", 400, RoboBuddyGameTests::sortsSeveralItemTypes);
        test("unowned_companion_still_works", 400, RoboBuddyGameTests::unownedCompanionStillWorks);
        test("wild_companion_can_be_claimed", 100, RoboBuddyGameTests::wildCompanionCanBeClaimed);
        test(
                "fetch_stops_at_destination_capacity",
                400,
                RoboBuddyGameTests::fetchStopsAtDestinationCapacity);
        test("collects_and_stashes_drops", 400, RoboBuddyGameTests::collectsAndStashesDrops);
        test("harvests_and_replants", 300, RoboBuddyGameTests::harvestsAndReplants);
        test("replanting_spends_a_seed", 20, RoboBuddyGameTests::replantingSpendsASeed);
        test("core_refuses_plain_placement", 20, RoboBuddyGameTests::coreRefusesPlainPlacement);
        test("presses_button_after_delivery", 400, RoboBuddyGameTests::pressesButtonAfterDelivery);
        test(
                "presses_button_beside_double_chest_half",
                400,
                RoboBuddyGameTests::pressesButtonBesideDoubleChestHalf);
        test("ignores_work_outside_work_mode", 200, RoboBuddyGameTests::ignoresWorkOutsideWorkMode);
        test("death_drops_damaged_core", 100, RoboBuddyGameTests::deathDropsDamagedCore);
        test("void_kill_gives_core_to_owner", 100, RoboBuddyGameTests::voidKillGivesCoreToOwner);
        test("repairs_damaged_core", 100, RoboBuddyGameTests::repairsDamagedCore);
        test("emotion_transitions", 300, RoboBuddyGameTests::emotionTransitions);
        test("stays_and_sleeps", 300, RoboBuddyGameTests::staysAndSleeps);
        test("outpaces_copper_golem", 100, RoboBuddyGameTests::outpacesCopperGolem);
    }

    private RoboBuddyNeoForgeGameTest() {}

    private static void test(
            final String name, final int maxTicks, final Consumer<GameTestHelper> body) {
        TESTS.put(RoboBuddy.id(name), new Test(maxTicks, body));
    }

    @SubscribeEvent
    public static void registerFunctions(final RegisterEvent event) {
        event.register(
                Registries.TEST_FUNCTION,
                helper -> TESTS.forEach((name, test) -> helper.register(name, test.body())));
    }

    @SubscribeEvent
    public static void registerTests(final RegisterGameTestsEvent event) {
        final var environment = event.registerEnvironment(RoboBuddy.id("default"));
        TESTS.forEach(
                (name, test) ->
                        event.registerTest(
                                name,
                                new FunctionGameTestInstance(
                                        ResourceKey.create(Registries.TEST_FUNCTION, name),
                                        new TestData<>(
                                                environment,
                                                EMPTY_STRUCTURE,
                                                test.maxTicks(),
                                                0,
                                                true))));
    }

    private record Test(int maxTicks, Consumer<GameTestHelper> body) {}
}
