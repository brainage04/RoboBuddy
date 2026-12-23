package io.github.brainage04.robobuddy;

import io.github.brainage04.robobuddy.block.RobotCoreBlock;
import io.github.brainage04.robobuddy.gametest.ServerGameTest;
import io.github.brainage04.robobuddy.registry.ModBlocks;
import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotAssembly;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.RobotHealing;
import io.github.brainage04.robobuddy.robot.work.HarvestTask;
import io.github.brainage04.robobuddy.robot.work.SortingRules;
import io.github.brainage04.robobuddy.robot.work.WorkContext;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Behaviour tests for the companion, run on a server through the Fabric GameTest wrappers. */
public final class RoboBuddyGameTests {
    private static final int FLOOR_SIZE = 7;
    private static final float LOW_HEALTH = 5.0F;
    private static final int SLEEP_WAIT_TICKS = 215;
    private static final int MATURE_AGE = 7;
    private static final int STACK = 64;
    private static final int CHEST_SLOTS = 27;
    private static final double FAR_AWAY = 40.0;
    private static final int BRICK_COUNT = 40;
    private static final int GROUP_COUNT = 10;
    private static final int GEM_COUNT = 3;
    private static final int SORT_DEADLINE_TICKS = 300;
    private static final Vec3 OWNER_SPOT = new Vec3(3.5, 1.0, 6.5);

    private RoboBuddyGameTests() {}

    // ---- helpers
    // ---------------------------------------------------------------------------------------------

    private static void floor(final GameTestHelper helper) {
        for (int x = 0; x <= FLOOR_SIZE; x++) {
            for (int z = 0; z <= FLOOR_SIZE; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
            }
        }
    }

    /** A survival player with a connection, added to the test level so ownership can resolve it. */
    private static ServerPlayer mockOwner(final GameTestHelper helper) {
        final ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(
                helper.getLevel().getServer(),
                connection,
                player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false));
        player.setPos(helper.absoluteVec(OWNER_SPOT));
        helper.getLevel().addNewPlayer(player);
        return player;
    }

    private static RobotEntity ownedRobot(
            final GameTestHelper helper, final BlockPos pos, final ServerPlayer owner) {
        final RobotEntity robot = helper.spawn(ModEntities.ROBOT, pos);
        robot.tame(owner);
        return robot;
    }

    private static ChestBlockEntity chest(
            final GameTestHelper helper,
            final BlockPos pos,
            final Block block,
            final ItemStack... items) {
        helper.setBlock(pos, block);
        final ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
        for (int slot = 0; slot < items.length; slot++) {
            chest.setItem(slot, items[slot]);
        }
        return chest;
    }

    private static int count(final Container container, final Item item) {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            final ItemStack stack = container.getItem(slot);
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    // ---- crafting and assembly
    // -------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void robotCoreCrafting(final GameTestHelper helper) {
        final CraftingInput input =
                CraftingInput.of(
                        3,
                        3,
                        List.of(
                                new ItemStack(Items.AMETHYST_SHARD),
                                new ItemStack(Items.REDSTONE_BLOCK),
                                new ItemStack(Items.AMETHYST_SHARD),
                                new ItemStack(Items.IRON_BLOCK),
                                new ItemStack(Items.DIAMOND),
                                new ItemStack(Items.IRON_BLOCK),
                                new ItemStack(Items.COPPER_INGOT),
                                new ItemStack(Items.GLOWSTONE),
                                new ItemStack(Items.COPPER_INGOT)));
        final ItemStack crafted =
                helper.getLevel()
                        .getServer()
                        .getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                        .orElseThrow(() -> new AssertionError("No recipe for the Robot Core"))
                        .value()
                        .assemble(input);
        helper.assertTrue(crafted.is(ModItems.ROBOT_CORE), "The recipe must craft a Robot Core");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assemblyOnChassis(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer player = mockOwner(helper);
        final ItemStack core = new ItemStack(ModItems.ROBOT_CORE);
        core.set(DataComponents.CUSTOM_NAME, Component.literal("Bolt"));
        core.set(ModComponents.ROBOT_MODE, EnumRobotMode.WORK);
        final Block[] chassis = {
            Blocks.IRON_BLOCK,
            Blocks.COPPER_BLOCK.weathering().unaffected(),
            Blocks.COPPER_BLOCK.waxed().oxidized()
        };
        for (int i = 0; i < chassis.length; i++) {
            final BlockPos base = new BlockPos(1 + i * 2, 1, 1);
            helper.setBlock(base, chassis[i]);
            final BlockState coreState =
                    ModBlocks.ROBOT_CORE
                            .defaultBlockState()
                            .setValue(RobotCoreBlock.FACING, Direction.SOUTH);
            helper.setBlock(base.above(), coreState);
            ModBlocks.ROBOT_CORE.setPlacedBy(
                    helper.getLevel(), helper.absolutePos(base.above()), coreState, player, core);
            helper.assertBlockPresent(Blocks.AIR, base);
            helper.assertBlockPresent(Blocks.AIR, base.above());
        }
        final List<RobotEntity> robots =
                helper.getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0));
        helper.assertTrue(
                robots.size() == chassis.length, "One companion per chassis, got " + robots.size());
        for (final RobotEntity robot : robots) {
            helper.assertTrue(robot.isOwnedBy(player), "The placer owns the companion");
            helper.assertTrue(robot.isTame(), "The companion starts tame");
            helper.assertTrue(
                    "Bolt".equals(robot.getCustomName().getString()),
                    "The core's name carries over");
            helper.assertTrue(
                    robot.getMode() == EnumRobotMode.WORK, "The core's mode carries over");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void coreOnPlainBlockDoesNothing(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer player = mockOwner(helper);
        final BlockPos base = new BlockPos(2, 1, 2);
        helper.setBlock(base, Blocks.STONE);
        final BlockState coreState = ModBlocks.ROBOT_CORE.defaultBlockState();
        helper.setBlock(base.above(), coreState);
        ModBlocks.ROBOT_CORE.setPlacedBy(
                helper.getLevel(),
                helper.absolutePos(base.above()),
                coreState,
                player,
                new ItemStack(ModItems.ROBOT_CORE));
        helper.assertBlockPresent(ModBlocks.ROBOT_CORE, base.above());
        helper.assertBlockPresent(Blocks.STONE, base);
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0))
                        .isEmpty(),
                "No companion without a chassis");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void assemblyByUsingCore(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer player = mockOwner(helper);
        final BlockPos base = new BlockPos(3, 1, 3);
        helper.setBlock(base, Blocks.IRON_BLOCK);
        final ItemStack core = new ItemStack(ModItems.ROBOT_CORE, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, core);
        final BlockPos absolute = helper.absolutePos(base);
        final InteractionResult result =
                core.useOn(
                        new UseOnContext(
                                player,
                                InteractionHand.MAIN_HAND,
                                new BlockHitResult(
                                        Vec3.atCenterOf(absolute),
                                        Direction.NORTH,
                                        absolute,
                                        false)));
        helper.assertTrue(result.consumesAction(), "Using the core on a chassis assembles");
        helper.assertTrue(core.getCount() == 1, "Assembling uses up one core");
        helper.assertBlockPresent(Blocks.AIR, base);
        helper.assertEntityPresent(ModEntities.ROBOT, base);
        helper.succeed();
    }

    @ServerGameTest
    public static void coreRefusesPlainPlacement(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer player = mockOwner(helper);
        final BlockPos ground = new BlockPos(3, 1, 3);
        helper.setBlock(ground, Blocks.STONE);
        final ItemStack core = new ItemStack(ModItems.ROBOT_CORE);
        core.set(DataComponents.CUSTOM_NAME, Component.literal("Bolt"));
        player.setItemInHand(InteractionHand.MAIN_HAND, core);
        final BlockPos absolute = helper.absolutePos(ground);
        final InteractionResult result =
                core.useOn(
                        new UseOnContext(
                                player,
                                InteractionHand.MAIN_HAND,
                                new BlockHitResult(
                                        Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));
        helper.assertTrue(result == InteractionResult.FAIL, "A core is never placed as a block");
        helper.assertTrue(core.getCount() == 1, "The refused core stays in the hand");
        helper.assertBlockPresent(Blocks.AIR, ground.above());
        helper.succeed();
    }

    // ---- modes and interaction
    // -------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void modeCycling(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ServerPlayer stranger = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        helper.assertTrue(robot.getMode() == EnumRobotMode.FOLLOW, "Starts in Follow");
        helper.assertTrue(
                robot.mobInteract(stranger, InteractionHand.MAIN_HAND)
                        != InteractionResult.SUCCESS_SERVER,
                "A stranger cannot give orders");
        helper.assertTrue(
                robot.getMode() == EnumRobotMode.FOLLOW, "A stranger leaves the mode alone");

        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(robot.getMode() == EnumRobotMode.STAY, "Follow -> Stay");
        helper.assertTrue(robot.isOrderedToSit() && robot.isInSittingPose(), "Stay sits");

        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(robot.getMode() == EnumRobotMode.WORK, "Stay -> Work");
        helper.assertTrue(!robot.isOrderedToSit(), "Work stands up");
        helper.assertTrue(
                robot.blockPosition().equals(robot.getHomePos()),
                "Work anchors at the spot the companion stands on");

        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        owner.setShiftKeyDown(true);
        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                robot.getMode() == EnumRobotMode.FOLLOW, "Sneak + right-click cycles too");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void healingWithOres(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        final Item[] ores = {
            Items.RAW_IRON,
            Items.RAW_COPPER,
            Items.RAW_GOLD,
            Items.IRON_INGOT,
            Items.COPPER_INGOT,
            Items.GOLD_INGOT,
            Items.REDSTONE,
            Items.LAPIS_LAZULI,
            Items.AMETHYST_SHARD,
            Items.EMERALD,
            Items.DIAMOND,
            Items.NETHERITE_SCRAP,
            Items.NETHERITE_INGOT
        };
        for (final Item ore : ores) {
            robot.setHealth(LOW_HEALTH);
            final ItemStack stack = new ItemStack(ore, 2);
            owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
            robot.mobInteract(owner, InteractionHand.MAIN_HAND);
            final float expected =
                    Math.min(robot.getMaxHealth(), LOW_HEALTH + RobotHealing.amount(ore));
            helper.assertTrue(
                    robot.getHealth() == expected,
                    ore + " must heal to " + expected + ", got " + robot.getHealth());
            helper.assertTrue(stack.getCount() == 1, ore + " is used up one at a time");
        }
        helper.assertTrue(
                RobotHealing.amount(Items.IRON_INGOT) > RobotHealing.amount(Items.RAW_IRON)
                        && RobotHealing.amount(Items.COPPER_INGOT)
                                > RobotHealing.amount(Items.RAW_COPPER)
                        && RobotHealing.amount(Items.GOLD_INGOT)
                                > RobotHealing.amount(Items.RAW_GOLD)
                        && RobotHealing.amount(Items.NETHERITE_INGOT)
                                > RobotHealing.amount(Items.DIAMOND),
                "Smelted ores heal more than raw ones, and netherite more than diamond");
        robot.setHealth(LOW_HEALTH);
        final ItemStack apples = new ItemStack(Items.APPLE, 2);
        owner.setItemInHand(InteractionHand.MAIN_HAND, apples);
        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                robot.getHealth() == LOW_HEALTH && apples.getCount() == 2,
                "Food neither heals the companion nor is used up");
        robot.setHealth(robot.getMaxHealth());
        final ItemStack spare = new ItemStack(Items.DIAMOND, 2);
        owner.setItemInHand(InteractionHand.MAIN_HAND, spare);
        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                spare.getCount() == 2, "A healthy companion keeps the ore in the player's hand");
        helper.assertTrue(
                robot.getMode() == EnumRobotMode.FOLLOW,
                "Offering ore at full health does not change mode");
        helper.succeed();
    }

    // ---- combat
    // ----------------------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 300)
    public static void defendsOwner(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        final Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 1, 5));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setTarget(owner);
        owner.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1.0F);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            robot.getTarget() == zombie || zombie.isRemoved(),
                            "The companion targets what hurt its owner");
                    helper.assertTrue(
                            zombie.getHealth() < zombie.getMaxHealth() || zombie.isRemoved(),
                            "The companion hurts the attacker");
                });
    }

    @ServerGameTest(maxTicks = 300)
    public static void attacksWhatOwnerAttacks(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        final Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 1, 5));
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        owner.setLastHurtMob(zombie);
        helper.succeedWhen(
                () ->
                        helper.assertTrue(
                                robot.getTarget() == zombie
                                        || zombie.getHealth() < zombie.getMaxHealth(),
                                "The companion joins the owner's fight"));
    }

    @ServerGameTest(maxTicks = 100)
    public static void creepersAndOwnerSafety(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        final Creeper near = helper.spawn(EntityTypes.CREEPER, new BlockPos(2, 1, 2));
        final Creeper far = helper.spawn(EntityTypes.CREEPER, new BlockPos(7, 1, 7));
        near.teleportTo(owner.getX(), owner.getY(), owner.getZ());
        far.teleportTo(owner.getX() + 20, owner.getY(), owner.getZ());
        helper.assertTrue(
                !robot.wantsToAttack(near, owner), "Never charge a creeper beside the owner");
        helper.assertTrue(robot.wantsToAttack(far, owner), "A distant creeper is fair game");
        helper.succeed();
    }

    // ---- work: sorting, collecting, farming, switches
    // --------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void sortingRules(final GameTestHelper helper) {
        final SimpleContainer chest = new SimpleContainer(2);
        chest.setItem(0, new ItemStack(Items.OAK_PLANKS));
        helper.assertTrue(
                SortingRules.matches(new ItemStack(Items.OAK_PLANKS), chest), "same item");
        helper.assertTrue(
                SortingRules.matches(new ItemStack(Items.BIRCH_PLANKS), chest),
                "planks share the planks tag");
        helper.assertTrue(
                !SortingRules.matches(new ItemStack(Items.COBBLESTONE), chest), "different item");
        helper.assertTrue(
                SortingRules.capacity(new ItemStack(Items.OAK_PLANKS), chest) == 2 * STACK - 1,
                "one stack of room plus the 63 free spaces beside the first plank");
        final ItemStack rest =
                SortingRules.insert(chest, new ItemStack(Items.OAK_PLANKS, 2 * STACK));
        helper.assertTrue(
                rest.getCount() == 1,
                "the chest takes everything but one item, left " + rest.getCount());
        helper.assertTrue(
                chest.getItem(0).getCount() == STACK && chest.getItem(1).getCount() == STACK,
                "both slots fill up");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 400)
    public static void sortsSeveralItemTypes(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ChestBlockEntity input =
                chest(
                        helper,
                        new BlockPos(1, 1, 1),
                        Blocks.COPPER_CHEST.weathering().unaffected(),
                        new ItemStack(Items.OAK_PLANKS, BRICK_COUNT),
                        new ItemStack(Items.COBBLESTONE, STACK),
                        new ItemStack(Items.BIRCH_PLANKS, GROUP_COUNT),
                        new ItemStack(Items.DIAMOND, GEM_COUNT));
        final ChestBlockEntity planks =
                chest(helper, new BlockPos(6, 1, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final ChestBlockEntity stone =
                chest(
                        helper,
                        new BlockPos(6, 1, 3),
                        Blocks.CHEST,
                        new ItemStack(Items.COBBLESTONE));
        final ChestBlockEntity unrelated =
                chest(
                        helper,
                        new BlockPos(6, 1, 5),
                        Blocks.TRAPPED_CHEST,
                        new ItemStack(Items.STICK));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            count(planks, Items.OAK_PLANKS) == 1 + BRICK_COUNT
                                    && count(planks, Items.BIRCH_PLANKS) == GROUP_COUNT,
                            "Both plank types reach the chest that holds planks: oak "
                                    + count(planks, Items.OAK_PLANKS)
                                    + " birch "
                                    + count(planks, Items.BIRCH_PLANKS)
                                    + ", input oak "
                                    + count(input, Items.OAK_PLANKS)
                                    + ", pouch "
                                    + robot.getInventory()
                                    + ", at "
                                    + robot.blockPosition()
                                    + " mode "
                                    + robot.getMode());
                    helper.assertTrue(
                            count(stone, Items.COBBLESTONE) == 1 + STACK, "Cobblestone is sorted");
                    helper.assertTrue(
                            count(input, Items.DIAMOND) == GEM_COUNT,
                            "Items nobody wants stay put");
                    helper.assertTrue(
                            count(unrelated, Items.STICK) == 1
                                    && unrelated.countItem(Items.OAK_PLANKS) == 0,
                            "Unrelated chests are left alone");
                });
    }

    @ServerGameTest(maxTicks = 400)
    public static void unownedCompanionStillWorks(final GameTestHelper helper) {
        floor(helper);
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        final ChestBlockEntity planks =
                chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final BlockPos base = new BlockPos(3, 1, 3);
        helper.setBlock(base, Blocks.IRON_BLOCK);
        helper.assertTrue(
                RobotAssembly.assemble(
                        helper.getLevel(),
                        helper.absolutePos(base),
                        Direction.SOUTH,
                        null,
                        new ItemStack(ModItems.ROBOT_CORE)),
                "A core assembles without a player");
        final RobotEntity robot =
                helper.getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0))
                        .getFirst();
        helper.assertTrue(!robot.isTame(), "A companion nobody placed stays wild");
        robot.setMode(EnumRobotMode.WORK);
        final ServerPlayer claimer = mockOwner(helper);
        helper.startSequence()
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        count(planks, Items.OAK_PLANKS) == 1 + GROUP_COUNT,
                                        "A companion nobody owns still works: planks chest holds "
                                                + count(planks, Items.OAK_PLANKS)))
                .thenExecute(() -> robot.mobInteract(claimer, InteractionHand.MAIN_HAND))
                .thenExecute(
                        () -> {
                            helper.assertTrue(
                                    robot.isOwnedBy(claimer) && robot.isTame(),
                                    "The same companion can then be claimed");
                            helper.assertTrue(
                                    robot.getMode() == EnumRobotMode.WORK,
                                    "Claiming keeps it at its work");
                        })
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void wildCompanionCanBeClaimed(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer player = mockOwner(helper);
        final BlockPos base = new BlockPos(3, 1, 3);
        helper.setBlock(base, Blocks.IRON_BLOCK);
        RobotAssembly.assemble(
                helper.getLevel(),
                helper.absolutePos(base),
                Direction.SOUTH,
                null,
                new ItemStack(ModItems.ROBOT_CORE));
        final RobotEntity robot =
                helper.getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0))
                        .getFirst();
        robot.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                robot.isOwnedBy(player) && robot.isTame(), "An empty hand claims a wild companion");
        helper.assertTrue(robot.getMode() == EnumRobotMode.FOLLOW, "A claimed companion follows");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 400)
    public static void fetchStopsAtDestinationCapacity(final GameTestHelper helper) {
        floor(helper);
        final ChestBlockEntity input =
                chest(
                        helper,
                        new BlockPos(1, 1, 1),
                        Blocks.COPPER_CHEST.weathering().unaffected(),
                        new ItemStack(Items.OAK_PLANKS, STACK),
                        new ItemStack(Items.OAK_PLANKS, STACK));
        final ItemStack[] filler = new ItemStack[CHEST_SLOTS];
        filler[0] = new ItemStack(Items.OAK_PLANKS);
        for (int slot = 1; slot < CHEST_SLOTS; slot++) {
            filler[slot] = new ItemStack(Items.COBBLESTONE, STACK);
        }
        final ChestBlockEntity nearlyFull =
                chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, filler);
        final ChestBlockEntity other =
                chest(helper, new BlockPos(6, 1, 5), Blocks.CHEST, new ItemStack(Items.STICK));
        final RobotEntity robot = helper.spawn(ModEntities.ROBOT, new BlockPos(3, 1, 3));
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            count(nearlyFull, Items.OAK_PLANKS) == STACK,
                            "The matching chest fills up: " + count(nearlyFull, Items.OAK_PLANKS));
                    helper.assertTrue(
                            count(input, Items.OAK_PLANKS) == 2 * STACK - (STACK - 1),
                            "Only what fits is taken: " + count(input, Items.OAK_PLANKS));
                    helper.assertTrue(
                            count(other, Items.OAK_PLANKS) == 0,
                            "The leftover is not dumped in an unrelated chest");
                });
    }

    @ServerGameTest(maxTicks = 400)
    public static void collectsAndStashesDrops(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ChestBlockEntity planks =
                chest(helper, new BlockPos(6, 1, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final ChestBlockEntity other =
                chest(helper, new BlockPos(6, 1, 5), Blocks.CHEST, new ItemStack(Items.STICK));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.WORK);
        final ItemEntity matching = helper.spawnItem(Items.OAK_PLANKS, new BlockPos(2, 1, 2));
        final ItemEntity unmatched = helper.spawnItem(Items.GOLD_NUGGET, new BlockPos(2, 1, 4));
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            matching.isRemoved() && unmatched.isRemoved(),
                            "Both drops are picked up: matching removed "
                                    + matching.isRemoved()
                                    + " unmatched removed "
                                    + unmatched.isRemoved()
                                    + " pouch "
                                    + robot.getInventory()
                                    + " mode "
                                    + robot.getMode()
                                    + " pos "
                                    + robot.blockPosition()
                                    + " item "
                                    + matching.blockPosition()
                                    + " delay "
                                    + matching.hasPickUpDelay());
                    helper.assertTrue(
                            count(planks, Items.OAK_PLANKS) == 2,
                            "The matching drop goes to the planks chest");
                    helper.assertTrue(
                            count(planks, Items.GOLD_NUGGET) + count(other, Items.GOLD_NUGGET) == 1,
                            "A drop with no matching chest is stashed in a chest with room");
                });
    }

    @ServerGameTest(maxTicks = 300)
    public static void harvestsAndReplants(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final BlockPos crop = new BlockPos(2, 1, 5);
        helper.setBlock(crop.below(), Blocks.FARMLAND);
        helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, MATURE_AGE));
        final BlockPos young = new BlockPos(4, 1, 5);
        helper.setBlock(young.below(), Blocks.FARMLAND);
        helper.setBlock(young, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 1));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.getInventory().addItem(new ItemStack(Items.WHEAT_SEEDS));
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(
                () -> {
                    helper.assertBlockProperty(crop, CropBlock.AGE, 0);
                    helper.assertTrue(
                            robot.getInventory().countItem(Items.WHEAT) >= 1,
                            "The harvest lands in the pouch");
                    helper.assertBlockProperty(young, CropBlock.AGE, 1);
                });
    }

    @ServerGameTest
    public static void replantingSpendsASeed(final GameTestHelper helper) {
        final ItemStack seed = new ItemStack(Items.WHEAT_SEEDS);
        final List<ItemStack> drops =
                List.of(new ItemStack(Items.WHEAT), new ItemStack(Items.WHEAT_SEEDS, 2));
        final SimpleContainer pouch = new SimpleContainer(2);
        pouch.setItem(0, new ItemStack(Items.WHEAT_SEEDS));
        helper.assertTrue(HarvestTask.takeSeed(drops, pouch, seed), "A dropped seed pays first");
        helper.assertTrue(drops.get(1).getCount() == 1, "One dropped seed is spent");
        helper.assertTrue(pouch.getItem(0).getCount() == 1, "The pouch is untouched");
        final List<ItemStack> bare = List.of(new ItemStack(Items.WHEAT));
        helper.assertTrue(HarvestTask.takeSeed(bare, pouch, seed), "The pouch pays next");
        helper.assertTrue(pouch.getItem(0).isEmpty(), "One pouch seed is spent");
        helper.assertTrue(
                !HarvestTask.takeSeed(bare, pouch, seed), "No seed anywhere means no replant");
        helper.assertTrue(bare.get(0).getCount() == 1, "A failed replant spends nothing");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 400)
    public static void pressesButtonAfterDelivery(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final BlockPos button = new BlockPos(7, 1, 3);
        helper.setBlock(
                button,
                Blocks.STONE_BUTTON
                        .defaultBlockState()
                        .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
        final BlockPos decoy = new BlockPos(4, 1, 3);
        helper.setBlock(
                decoy,
                Blocks.STONE_BUTTON
                        .defaultBlockState()
                        .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(
                () -> {
                    helper.assertBlockProperty(button, ButtonBlock.POWERED, true);
                    helper.assertBlockProperty(decoy, ButtonBlock.POWERED, false);
                });
    }

    @ServerGameTest(maxTicks = 400)
    public static void pressesButtonBesideDoubleChestHalf(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        final BlockPos left = new BlockPos(6, 1, 3);
        final BlockPos right = new BlockPos(7, 1, 3);
        helper.setBlock(
                left,
                Blocks.CHEST
                        .defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(
                right,
                Blocks.CHEST
                        .defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.NORTH)
                        .setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.getBlockEntity(left, ChestBlockEntity.class)
                .setItem(0, new ItemStack(Items.OAK_PLANKS));
        final BlockPos button = new BlockPos(8, 1, 3);
        helper.setBlock(
                button,
                Blocks.STONE_BUTTON
                        .defaultBlockState()
                        .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(() -> helper.assertBlockProperty(button, ButtonBlock.POWERED, true));
    }

    @ServerGameTest(maxTicks = 200)
    public static void ignoresWorkOutsideWorkMode(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ChestBlockEntity input =
                chest(
                        helper,
                        new BlockPos(1, 1, 1),
                        Blocks.COPPER_CHEST.weathering().unaffected(),
                        new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        helper.runAfterDelay(
                SORT_DEADLINE_TICKS / 2,
                () -> {
                    helper.assertTrue(
                            count(input, Items.OAK_PLANKS) == GROUP_COUNT,
                            "A companion in Follow mode leaves the chests alone");
                    helper.succeed();
                });
    }

    // ---- survivability
    // ---------------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void deathDropsDamagedCore(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setCustomName(Component.literal("Bolt"));
        robot.setMode(EnumRobotMode.STAY);
        robot.getInventory().addItem(new ItemStack(Items.IRON_INGOT, 3));
        robot.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().generic(), Float.MAX_VALUE);
        final List<ItemEntity> drops =
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0));
        final ItemStack core =
                drops.stream()
                        .map(ItemEntity::getItem)
                        .filter(stack -> stack.is(ModItems.DAMAGED_ROBOT_CORE))
                        .findFirst()
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "No Damaged Robot Core dropped: dying "
                                                        + robot.isDeadOrDying()
                                                        + " health "
                                                        + robot.getHealth()
                                                        + " drops "
                                                        + drops));
        helper.assertTrue(
                "Bolt".equals(core.get(DataComponents.CUSTOM_NAME).getString()),
                "The damaged core keeps the name");
        helper.assertTrue(
                core.get(ModComponents.ROBOT_MODE) == EnumRobotMode.STAY,
                "The damaged core keeps the mode");
        helper.assertTrue(
                drops.stream().anyMatch(drop -> drop.getItem().is(Items.IRON_INGOT)),
                "The pouch spills");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void voidKillGivesCoreToOwner(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.hurtServer(
                helper.getLevel(),
                helper.getLevel().damageSources().fellOutOfWorld(),
                Float.MAX_VALUE);
        helper.assertTrue(
                owner.getInventory().contains(stack -> stack.is(ModItems.DAMAGED_ROBOT_CORE)),
                "A companion lost to the void is returned to its owner's inventory");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void repairsDamagedCore(final GameTestHelper helper) {
        final ServerPlayer player = mockOwner(helper);
        final ItemStack damaged = new ItemStack(ModItems.DAMAGED_ROBOT_CORE);
        damaged.set(DataComponents.CUSTOM_NAME, Component.literal("Bolt"));
        damaged.set(ModComponents.ROBOT_MODE, EnumRobotMode.STAY);

        for (final Item ingot : new Item[] {Items.IRON_INGOT, Items.COPPER_INGOT}) {
            final CraftingInput input =
                    CraftingInput.of(
                            2,
                            2,
                            List.of(
                                    damaged.copy(),
                                    new ItemStack(ingot),
                                    new ItemStack(ingot),
                                    ItemStack.EMPTY));
            final ItemStack crafted =
                    helper.getLevel()
                            .getServer()
                            .getRecipeManager()
                            .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                            .orElseThrow(() -> new AssertionError("No repair recipe for " + ingot))
                            .value()
                            .assemble(input);
            helper.assertTrue(crafted.is(ModItems.ROBOT_CORE), "The grid repairs to a Robot Core");
            helper.assertTrue(
                    "Bolt".equals(crafted.get(DataComponents.CUSTOM_NAME).getString())
                            && crafted.get(ModComponents.ROBOT_MODE) == EnumRobotMode.STAY,
                    "The grid repair keeps name and mode");
        }

        final AnvilMenu anvil = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
        anvil.getSlot(0).set(damaged.copy());
        anvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT, 2));
        final ItemStack result = anvil.getSlot(2).getItem();
        helper.assertTrue(result.is(ModItems.ROBOT_CORE), "The anvil repairs to a Robot Core");
        helper.assertTrue(
                "Bolt".equals(result.get(DataComponents.CUSTOM_NAME).getString())
                        && result.get(ModComponents.ROBOT_MODE) == EnumRobotMode.STAY,
                "The anvil repair keeps name and mode");
        anvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT, 1));
        helper.assertTrue(anvil.getSlot(2).getItem().isEmpty(), "One ingot is not enough");
        helper.succeed();
    }

    // ---- emotions
    // --------------------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 300)
    public static void emotionTransitions(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        // Up, not sideways: 40 blocks to the side stands the plot of another test.
        owner.teleportTo(owner.getX(), owner.getY() + FAR_AWAY, owner.getZ());
        final Zombie[] attacker = new Zombie[1];
        helper.startSequence()
                .thenExecuteAfter(
                        2,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.IDLE_BLINK
                                                || robot.getEmotion() == EnumRobotEmotion.CURIOUS,
                                        "Calm face when nothing happens"))
                .thenExecute(() -> robot.setHealth(LOW_HEALTH))
                .thenExecuteAfter(
                        2,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.WORRIED_LOW_HP,
                                        "Worried at low health"))
                .thenExecute(
                        () -> {
                            owner.setItemInHand(
                                    InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
                            robot.mobInteract(owner, InteractionHand.MAIN_HAND);
                        })
                .thenExecuteAfter(
                        2,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.EATING_ORE,
                                        "Absorbing ore shows the eating face"))
                .thenExecuteAfter(
                        30,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.HAPPY,
                                        "Happy after the meal"))
                .thenExecuteAfter(
                        60,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.IDLE_BLINK
                                                || robot.getEmotion() == EnumRobotEmotion.CURIOUS,
                                        "Back to a calm face, not " + robot.getEmotion()))
                .thenExecute(
                        () -> {
                            final Zombie zombie =
                                    helper.spawn(EntityTypes.ZOMBIE, new BlockPos(6, 1, 6));
                            zombie.setItemSlot(
                                    EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                            attacker[0] = zombie;
                            robot.setTarget(zombie);
                        })
                .thenExecuteAfter(
                        2,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.COMBAT_ALERT,
                                        "Alert while it has a target"))
                .thenExecute(
                        () -> {
                            attacker[0].discard();
                            robot.setTarget(null);
                            // At work it would hunt a zombie of a neighbouring test.
                            robot.setNoAi(true);
                            robot.setMode(EnumRobotMode.WORK);
                            robot.markWorking();
                        })
                .thenExecuteAfter(
                        1,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.FOCUSED_WORKING,
                                        "Focused while working"))
                .thenExecute(() -> helper.killAllEntities())
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 300)
    public static void staysAndSleeps(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        owner.teleportTo(owner.getX() + 40, owner.getY(), owner.getZ());
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.STAY);
        helper.runAfterDelay(
                SLEEP_WAIT_TICKS,
                () -> {
                    helper.assertTrue(
                            robot.isRobotSleeping(), "A companion left in Stay powers down");
                    helper.assertTrue(
                            robot.getEmotion() == EnumRobotEmotion.SLEEPY,
                            "Sleeping shows the sleepy face");
                    helper.succeed();
                });
    }

    // ---- balance against the vanilla Copper Golem
    // ------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void outpacesCopperGolem(final GameTestHelper helper) {
        final double golemSpeed =
                CopperGolem.createAttributes().build().getBaseValue(Attributes.MOVEMENT_SPEED);
        final double robotSpeed =
                RobotEntity.createAttributes().build().getBaseValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(robotSpeed > golemSpeed, "Faster than a Copper Golem");
        helper.assertTrue(
                WorkContext.CONTAINER_INTERACT_TICKS
                        < TransportItemsBetweenContainers.TARGET_INTERACTION_TIME,
                "Visits chests faster than a Copper Golem");
        helper.assertTrue(
                RobotEntity.POUCH_SIZE * STACK > 2 * STACK,
                "Carries more than a Copper Golem's single stack");
        helper.succeed();
    }
}
