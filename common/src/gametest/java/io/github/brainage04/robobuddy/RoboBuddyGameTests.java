package io.github.brainage04.robobuddy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.brainage04.robobuddy.block.RobotCoreBlock;
import io.github.brainage04.robobuddy.gametest.ServerGameTest;
import io.github.brainage04.robobuddy.item.RobotCoreItem;
import io.github.brainage04.robobuddy.item.RobotCoreRepair;
import io.github.brainage04.robobuddy.registry.ModBlocks;
import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotAssembly;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.RobotHealing;
import io.github.brainage04.robobuddy.robot.goal.RobotWorkGoal;
import io.github.brainage04.robobuddy.robot.work.ContainerScanner;
import io.github.brainage04.robobuddy.robot.work.FetchTask;
import io.github.brainage04.robobuddy.robot.work.HarvestTask;
import io.github.brainage04.robobuddy.robot.work.PickupTask;
import io.github.brainage04.robobuddy.robot.work.SortingRules;
import io.github.brainage04.robobuddy.robot.work.WorkContext;
import io.github.brainage04.robobuddy.robot.work.WorkTask;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.entity.animal.golem.CopperGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.SculkSensorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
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
    private static final int LEVER_ON_TICKS = 15;
    private static final int QUIET_TICKS = 100;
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
        return connectedPlayer(helper).player();
    }

    /** A mock player whose outbound packets can be read back from {@code channel}. */
    private record ConnectedPlayer(ServerPlayer player, EmbeddedChannel channel) {}

    private static ConnectedPlayer connectedPlayer(final GameTestHelper helper) {
        final ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        final EmbeddedChannel channel = new EmbeddedChannel(connection);
        new ServerGamePacketListenerImpl(
                helper.getLevel().getServer(),
                connection,
                player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false));
        player.setPos(helper.absoluteVec(OWNER_SPOT));
        helper.getLevel().addNewPlayer(player);
        return new ConnectedPlayer(player, channel);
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
                RobotHealing.amount(Items.COPPER_INGOT) == 4.5F
                        && RobotHealing.amount(Items.IRON_INGOT) == 6.0F
                        && RobotHealing.amount(Items.GOLD_INGOT) == 6.0F,
                "An ingot heals 1.5 times what its raw ore does");
        helper.assertTrue(
                RobotHealing.amount(Items.NETHERITE_INGOT) > RobotHealing.amount(Items.DIAMOND),
                "Netherite heals more than diamond");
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

    /** Off the ground it has no path yet, which must not count as a chest it cannot reach. */
    @ServerGameTest(maxTicks = 150)
    public static void worksRightAfterAFall(final GameTestHelper helper) {
        floor(helper);
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        final ChestBlockEntity planks =
                chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 3, 3), mockOwner(helper));
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(
                () ->
                        helper.assertTrue(
                                count(planks, Items.OAK_PLANKS) == 1 + GROUP_COUNT,
                                "The planks are sorted at once, not after a pause: "
                                        + count(planks, Items.OAK_PLANKS)));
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

    @ServerGameTest(maxTicks = 600)
    public static void pressesButtonOnceWhenAllIsDone(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT),
                new ItemStack(Items.COBBLESTONE, GROUP_COUNT));
        chest(helper, new BlockPos(4, 1, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final ChestBlockEntity stone =
                chest(
                        helper,
                        new BlockPos(6, 1, 5),
                        Blocks.CHEST,
                        new ItemStack(Items.COBBLESTONE));
        final BlockPos button = new BlockPos(5, 1, 1);
        final BlockPos decoy = new BlockPos(3, 1, 5);
        for (final BlockPos pos : List.of(button, decoy)) {
            helper.setBlock(
                    pos,
                    Blocks.STONE_BUTTON
                            .defaultBlockState()
                            .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
        }
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.WORK);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(button, ButtonBlock.POWERED, true))
                .thenExecute(
                        () ->
                                helper.assertTrue(
                                        count(stone, Items.COBBLESTONE) == 1 + GROUP_COUNT,
                                        "It presses only after the last delivery"))
                .thenWaitUntil(() -> helper.assertBlockProperty(button, ButtonBlock.POWERED, false))
                .thenExecuteFor(
                        QUIET_TICKS,
                        () -> {
                            helper.assertBlockProperty(button, ButtonBlock.POWERED, false);
                            helper.assertBlockProperty(decoy, ButtonBlock.POWERED, false);
                        })
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 600)
    public static void tellsItsOwnerOnceWhenAllIsDone(final GameTestHelper helper) {
        floor(helper);
        final ConnectedPlayer owner = connectedPlayer(helper);
        final ChestBlockEntity input =
                chest(
                        helper,
                        new BlockPos(1, 1, 1),
                        Blocks.COPPER_CHEST.weathering().unaffected(),
                        new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        final ChestBlockEntity planks =
                chest(helper, new BlockPos(6, 1, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final BlockPos crop = new BlockPos(2, 1, 5);
        helper.setBlock(crop.below(), Blocks.FARMLAND);
        helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, MATURE_AGE));
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner.player());
        robot.setMode(EnumRobotMode.WORK);
        final Component[] message = new Component[1];
        helper.startSequence()
                .thenWaitUntil(
                        () -> {
                            message[0] = lastOverlay(owner.channel());
                            helper.assertTrue(
                                    isTranslation(message[0], "robobuddy.message.done"),
                                    "The owner is told, last heard " + message[0]);
                        })
                .thenExecute(
                        () -> {
                            helper.assertBlockProperty(crop, CropBlock.AGE, 0);
                            helper.assertTrue(
                                    count(planks, Items.OAK_PLANKS) == 1 + GROUP_COUNT,
                                    "It tells only after the last delivery");
                            final int sorted =
                                    planks.countItem(Items.OAK_PLANKS)
                                            + planks.countItem(Items.WHEAT)
                                            + planks.countItem(Items.WHEAT_SEEDS)
                                            - 1;
                            final Component work =
                                    (Component)
                                            ((TranslatableContents) message[0].getContents())
                                                    .getArgs()[1];
                            helper.assertTrue(
                                    isTranslation(
                                                    work.getSiblings().getFirst(),
                                                    "robobuddy.message.done.items")
                                            && firstArgument(work.getSiblings().getFirst())
                                                    .equals(sorted)
                                            && isTranslation(
                                                    work.getSiblings().getLast(),
                                                    "robobuddy.message.done.crops.one"),
                                    "It names " + sorted + " items and one crop, not " + work);
                            helper.assertTrue(
                                    robot.getEmotion() == EnumRobotEmotion.HAPPY,
                                    "It cheers, not " + robot.getEmotion());
                            input.setItem(0, new ItemStack(Items.OAK_PLANKS));
                        })
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        count(planks, Items.OAK_PLANKS) == 2 + GROUP_COUNT,
                                        "It goes on working"))
                .thenExecuteFor(
                        QUIET_TICKS,
                        () ->
                                helper.assertTrue(
                                        lastOverlay(owner.channel()) == null,
                                        "It keeps quiet for a minute after a report"))
                .thenExecute(
                        () -> {
                            robot.setMode(EnumRobotMode.WORK);
                            input.setItem(0, new ItemStack(Items.OAK_PLANKS));
                        })
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        isTranslation(
                                                lastOverlay(owner.channel()),
                                                "robobuddy.message.done"),
                                        "Work it was just given is reported at once"))
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 400)
    public static void stashesInAnEmptyChestFirst(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ChestBlockEntity near =
                chest(helper, new BlockPos(3, 1, 1), Blocks.CHEST, new ItemStack(Items.STICK));
        final ChestBlockEntity empty = chest(helper, new BlockPos(7, 1, 7), Blocks.CHEST);
        final RobotEntity robot = ownedRobot(helper, new BlockPos(3, 1, 3), owner);
        robot.setMode(EnumRobotMode.WORK);
        helper.spawnItem(Items.GOLD_NUGGET, new BlockPos(2, 1, 2));
        helper.succeedWhen(
                () ->
                        helper.assertTrue(
                                count(empty, Items.GOLD_NUGGET) == 1
                                        && count(near, Items.GOLD_NUGGET) == 0,
                                "The nugget goes to the empty chest, not to the sticks"));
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

    // ---- polish helpers
    // -----------------------------------------------------------------------------------------

    private static final int RIDE_WAIT_TICKS = 60;
    private static final int PLACE_WAIT_TICKS = 40;
    private static final int EAT_VIBRATION_FREQUENCY = 8;
    private static final int PENDING_ITEM_STEPS = 400;
    private static final double BORDER_OFFSET = 1000.0;
    private static final BlockPos CHASSIS = new BlockPos(3, 1, 3);
    private static final BlockPos INPUT_CHEST = new BlockPos(4, 1, 3);

    private static JsonObject json(final String path) {
        try (InputStream in = RoboBuddyGameTests.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new AssertionError(path + " is not packaged");
            }
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (final IOException e) {
            throw new AssertionError(path + " cannot be read", e);
        }
    }

    private static Component lastOverlay(final EmbeddedChannel channel) {
        Component last = null;
        Object outbound = channel.readOutbound();
        while (outbound != null) {
            if (outbound instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                last = chat.content();
            }
            outbound = channel.readOutbound();
        }
        return last;
    }

    private static Object firstArgument(final Component component) {
        return ((TranslatableContents) component.getContents()).getArgs()[0];
    }

    private static boolean isTranslation(final Component component, final String key) {
        return component != null
                && component.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals(key);
    }

    private static ItemStack dyeStack(final DyeColor color, final int count) {
        for (final Item item : BuiltInRegistries.ITEM) {
            final ItemStack stack = new ItemStack(item, count);
            if (stack.is(ItemTags.DYES) && stack.get(DataComponents.DYE) == color) {
                return stack;
            }
        }
        throw new AssertionError("No dye item for " + color);
    }

    private static RobotEntity onlyRobot(final GameTestHelper helper) {
        final List<RobotEntity> robots =
                helper.getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0));
        helper.assertTrue(robots.size() == 1, "Exactly one companion, got " + robots.size());
        return robots.getFirst();
    }

    private static int droppedCount(final GameTestHelper helper, final Item item) {
        int total = 0;
        for (final ItemEntity drop :
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0))) {
            if (drop.getItem().is(item)) {
                total += drop.getItem().getCount();
            }
        }
        return total;
    }

    private static void runToEnd(final GameTestHelper helper, final WorkTask task) {
        for (int step = 0; step < PENDING_ITEM_STEPS; step++) {
            if (task.tick()) {
                return;
            }
        }
        helper.fail("The task never finished");
    }

    private static boolean advancementDone(
            final ServerPlayer player, final GameTestHelper helper, final String path) {
        final AdvancementHolder holder =
                helper.getLevel().getServer().getAdvancements().get(RoboBuddy.id(path));
        helper.assertTrue(holder != null, "The server must load advancement " + path);
        return player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void seal(final GameTestHelper helper, final BlockPos cell, final Block wall) {
        for (final Direction side : Direction.values()) {
            helper.setBlock(cell.relative(side), wall);
        }
    }

    // ---- polish: hints, names, sounds, hurt feedback
    // ---------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void actionBarNamesTheCompanion(final GameTestHelper helper) {
        floor(helper);
        final ConnectedPlayer owner = connectedPlayer(helper);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner.player());
        robot.mobInteract(owner.player(), InteractionHand.MAIN_HAND);
        final Component unnamed = lastOverlay(owner.channel());
        helper.assertTrue(
                isTranslation(unnamed, "robobuddy.message.mode"),
                "Changing mode tells the owner: " + unnamed);
        final Component shown =
                (Component) ((TranslatableContents) unnamed.getContents()).getArgs()[0];
        helper.assertTrue(
                isTranslation(shown, "entity.robobuddy.robot"),
                "An unnamed companion is called RoboBuddy, not " + shown);
        robot.setCustomName(Component.literal("Bolt"));
        robot.mobInteract(owner.player(), InteractionHand.MAIN_HAND);
        final Component named = lastOverlay(owner.channel());
        helper.assertTrue(
                "Bolt"
                        .equals(
                                ((Component)
                                                ((TranslatableContents) named.getContents())
                                                        .getArgs()[0])
                                        .getString()),
                "A named companion is called by its name");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void coreOnAnotherBlockExplainsAssembly(final GameTestHelper helper) {
        floor(helper);
        final ConnectedPlayer owner = connectedPlayer(helper);
        final BlockPos ground = new BlockPos(3, 1, 3);
        helper.setBlock(ground, Blocks.STONE);
        final ItemStack core = new ItemStack(ModItems.ROBOT_CORE);
        owner.player().setItemInHand(InteractionHand.MAIN_HAND, core);
        final BlockPos absolute = helper.absolutePos(ground);
        final InteractionResult result =
                core.useOn(
                        new UseOnContext(
                                owner.player(),
                                InteractionHand.MAIN_HAND,
                                new BlockHitResult(
                                        Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));
        helper.assertTrue(result == InteractionResult.FAIL, "The core is refused");
        final Component hint = lastOverlay(owner.channel());
        helper.assertTrue(
                isTranslation(hint, RobotCoreItem.ASSEMBLY_HINT_KEY),
                "The action bar explains how to assemble: " + hint);
        helper.assertTrue(
                !hint.getString().contains("\n"), "The hint is a single line: " + hint.getString());
        final Component tooltip = core.get(DataComponents.LORE).lines().getFirst();
        helper.assertTrue(
                isTranslation(tooltip, "item.robobuddy.robot_core.tooltip"),
                "The core's tooltip is a translatable hint, not a raw key");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void soundEventsMapToSubtitledVanillaSounds(final GameTestHelper helper) {
        final JsonObject sounds = json("/assets/robobuddy/sounds.json");
        final JsonObject lang = json("/assets/robobuddy/lang/en_us.json");
        final Set<String> registered = new HashSet<>();
        for (final Identifier id : BuiltInRegistries.SOUND_EVENT.keySet()) {
            if (id.getNamespace().equals(RoboBuddy.MOD_ID)) {
                registered.add(id.getPath());
            }
        }
        helper.assertTrue(
                registered.equals(sounds.keySet()),
                "sounds.json and the registered events agree: "
                        + registered
                        + " vs "
                        + sounds.keySet());
        for (final String path : sounds.keySet()) {
            final JsonObject event = sounds.getAsJsonObject(path);
            final String subtitle = event.get("subtitle").getAsString();
            helper.assertTrue(lang.has(subtitle), path + " subtitle " + subtitle + " has no text");
            for (final JsonElement entry : event.getAsJsonArray("sounds")) {
                final JsonObject sound = entry.getAsJsonObject();
                helper.assertTrue(
                        sound.get("type").getAsString().equals("event")
                                && BuiltInRegistries.SOUND_EVENT.containsKey(
                                        Identifier.parse(sound.get("name").getAsString())),
                        path + " points at a vanilla sound event that exists: " + sound);
            }
        }
        helper.succeed();
    }

    private static Identifier soundOf(
            final RobotEntity robot,
            final String method,
            final Class<?>[] types,
            final Object[] args) {
        try {
            final Method getter = RobotEntity.class.getDeclaredMethod(method, types);
            getter.setAccessible(true);
            return BuiltInRegistries.SOUND_EVENT.getKey((SoundEvent) getter.invoke(robot, args));
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError("Cannot read " + method, e);
        }
    }

    @ServerGameTest(maxTicks = 200)
    public static void hurtCompanionLooksAndSoundsDistressed(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final Identifier hurtSound =
                soundOf(
                        robot,
                        "getHurtSound",
                        new Class<?>[] {DamageSource.class},
                        new Object[] {null});
        final Identifier deathSound =
                soundOf(robot, "getDeathSound", new Class<?>[0], new Object[0]);
        helper.assertTrue(
                hurtSound.equals(RoboBuddy.id("entity.robot.whimper")),
                "Hurt is a whimper of its own, not " + hurtSound);
        helper.assertTrue(
                deathSound.equals(RoboBuddy.id("entity.robot.shut_down")),
                "Death is its own shut-down, not " + deathSound);
        helper.startSequence()
                .thenExecute(
                        () ->
                                robot.hurtServer(
                                        helper.getLevel(),
                                        helper.getLevel().damageSources().generic(),
                                        1.0F))
                .thenExecuteAfter(
                        2,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() == EnumRobotEmotion.HURT,
                                        "A hurt companion shows its hurt face, not "
                                                + robot.getEmotion()))
                .thenExecuteAfter(
                        RobotEntity.HURT_FACE_TICKS + PLACE_WAIT_TICKS,
                        () ->
                                helper.assertTrue(
                                        robot.getEmotion() != EnumRobotEmotion.HURT
                                                && robot.isAlive(),
                                        "The hurt face passes"))
                .thenSucceed();
    }

    // ---- polish: dye
    // ------------------------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void dyesTintTheCompanionAndPersist(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ServerPlayer stranger = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        helper.assertTrue(robot.getDye() == null, "A new companion is undyed");
        for (final DyeColor color : DyeColor.values()) {
            final ItemStack dye = dyeStack(color, 2);
            owner.setItemInHand(InteractionHand.MAIN_HAND, dye);
            robot.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(robot.getDye() == color, color + " dyes the companion");
            helper.assertTrue(dye.getCount() == 1, color + " is used up once");
            robot.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(dye.getCount() == 1, "The same color again is not wasted");
            helper.assertTrue(
                    robot.getMode() == EnumRobotMode.FOLLOW,
                    "Offering dye does not change the mode");
        }
        final DyeColor last = robot.getDye();
        stranger.setItemInHand(InteractionHand.MAIN_HAND, dyeStack(DyeColor.WHITE, 1));
        robot.mobInteract(stranger, InteractionHand.MAIN_HAND);
        helper.assertTrue(robot.getDye() == last, "A stranger cannot dye the companion");

        final TagValueOutput output =
                TagValueOutput.createWithContext(
                        ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        robot.saveWithoutId(output);
        final CompoundTag saved = output.buildResult();
        final RobotEntity loaded =
                ModEntities.ROBOT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        loaded.load(
                TagValueInput.create(
                        ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved));
        helper.assertTrue(loaded.getDye() == last, "The dye is saved with the companion");

        final RobotEntity plain = helper.spawn(ModEntities.ROBOT, new BlockPos(1, 1, 1));
        final TagValueOutput plainOutput =
                TagValueOutput.createWithContext(
                        ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        plain.saveWithoutId(plainOutput);
        final RobotEntity plainLoaded =
                ModEntities.ROBOT.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        plainLoaded.setDye(DyeColor.RED);
        plainLoaded.load(
                TagValueInput.create(
                        ProblemReporter.DISCARDING,
                        helper.getLevel().registryAccess(),
                        plainOutput.buildResult()));
        helper.assertTrue(plainLoaded.getDye() == null, "An undyed companion loads undyed");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void dyeSurvivesDeathRepairAndReassembly(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        robot.setDye(DyeColor.PURPLE);
        robot.hurtServer(
                helper.getLevel(), helper.getLevel().damageSources().generic(), Float.MAX_VALUE);
        final ItemStack damaged =
                helper
                        .getLevel()
                        .getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(1.0))
                        .stream()
                        .map(ItemEntity::getItem)
                        .filter(stack -> stack.is(ModItems.DAMAGED_ROBOT_CORE))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("No Damaged Robot Core dropped"));
        helper.assertTrue(
                damaged.get(ModComponents.ROBOT_DYE) == DyeColor.PURPLE,
                "The damaged core keeps the dye");
        final CraftingInput input =
                CraftingInput.of(
                        2,
                        2,
                        List.of(
                                damaged.copy(),
                                new ItemStack(Items.IRON_INGOT),
                                new ItemStack(Items.IRON_INGOT),
                                ItemStack.EMPTY));
        final ItemStack crafted =
                helper.getLevel()
                        .getServer()
                        .getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                        .orElseThrow(() -> new AssertionError("No repair recipe"))
                        .value()
                        .assemble(input);
        helper.assertTrue(
                crafted.get(ModComponents.ROBOT_DYE) == DyeColor.PURPLE,
                "The crafting repair keeps the dye");
        final ItemStack anvil = RobotCoreRepair.repaired(damaged);
        helper.assertTrue(
                anvil.get(ModComponents.ROBOT_DYE) == DyeColor.PURPLE,
                "The anvil repair keeps the dye");
        final BlockPos base = new BlockPos(5, 1, 5);
        helper.setBlock(base, Blocks.IRON_BLOCK);
        RobotAssembly.assemble(
                helper.getLevel(), helper.absolutePos(base), Direction.SOUTH, owner, crafted);
        final RobotEntity reborn =
                helper
                        .getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0))
                        .stream()
                        .filter(RobotEntity::isAlive)
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("No companion assembled"));
        helper.assertTrue(reborn.getDye() == DyeColor.PURPLE, "Reassembly restores the dye");
        helper.succeed();
    }

    // ---- polish: dispenser assembly
    // -----------------------------------------------------------------------------

    private static void armDispenser(
            final GameTestHelper helper,
            final BlockPos dispenser,
            final Direction facing,
            final ItemStack core) {
        helper.setBlock(
                dispenser,
                Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing));
        helper.getBlockEntity(dispenser, DispenserBlockEntity.class).setItem(0, core);
        helper.setBlock(dispenser.north(), Blocks.REDSTONE_BLOCK);
    }

    @ServerGameTest(maxTicks = 200)
    public static void dispenserAssemblesAFacingChassis(final GameTestHelper helper) {
        floor(helper);
        helper.setBlock(CHASSIS, Blocks.COPPER_BLOCK.waxed().oxidized());
        final ItemStack core = new ItemStack(ModItems.ROBOT_CORE);
        core.set(DataComponents.CUSTOM_NAME, Component.literal("Bolt"));
        core.set(ModComponents.ROBOT_MODE, EnumRobotMode.WORK);
        core.set(ModComponents.ROBOT_DYE, DyeColor.BLUE);
        final BlockPos dispenser = new BlockPos(2, 1, 3);
        armDispenser(helper, dispenser, Direction.EAST, core);
        helper.succeedWhen(
                () -> {
                    helper.assertBlockPresent(Blocks.AIR, CHASSIS);
                    final RobotEntity robot = onlyRobot(helper);
                    helper.assertTrue(!robot.isTame(), "A dispensed companion is wild");
                    helper.assertTrue(
                            "Bolt".equals(robot.getCustomName().getString())
                                    && robot.getMode() == EnumRobotMode.WORK
                                    && robot.getDye() == DyeColor.BLUE,
                            "Name, mode and dye carry over");
                    helper.assertTrue(
                            helper.getBlockEntity(dispenser, DispenserBlockEntity.class).isEmpty(),
                            "The dispenser used its core");
                });
    }

    @ServerGameTest(maxTicks = 200)
    public static void dispenserAssemblesOnTopOfAChassis(final GameTestHelper helper) {
        floor(helper);
        helper.setBlock(CHASSIS, Blocks.IRON_BLOCK);
        armDispenser(
                helper, new BlockPos(2, 2, 3), Direction.EAST, new ItemStack(ModItems.ROBOT_CORE));
        helper.succeedWhen(
                () -> {
                    helper.assertBlockPresent(Blocks.AIR, CHASSIS);
                    onlyRobot(helper);
                });
    }

    @ServerGameTest(maxTicks = 200)
    public static void dispenserDropsACoreWithoutAChassis(final GameTestHelper helper) {
        floor(helper);
        armDispenser(
                helper, new BlockPos(2, 1, 3), Direction.EAST, new ItemStack(ModItems.ROBOT_CORE));
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            droppedCount(helper, ModItems.ROBOT_CORE) == 1,
                            "The core is dropped like any item");
                    helper.assertTrue(
                            helper.getLevel()
                                    .getEntitiesOfClass(
                                            RobotEntity.class, helper.getBounds().inflate(1.0))
                                    .isEmpty(),
                            "No companion without a chassis");
                });
    }

    // ---- polish: vanilla parity
    // ----------------------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void nameTagAndLeadWorkLikeOnOtherMobs(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final ItemStack tag = new ItemStack(Items.NAME_TAG);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal("Bolt"));
        owner.setItemInHand(InteractionHand.MAIN_HAND, tag);
        helper.assertTrue(
                robot.interact(owner, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(),
                "A name tag is accepted");
        helper.assertTrue(
                robot.getCustomName() != null && "Bolt".equals(robot.getCustomName().getString()),
                "The name tag names the companion");
        helper.assertTrue(tag.isEmpty(), "The name tag is used up");
        final ItemStack lead = new ItemStack(Items.LEAD);
        owner.setItemInHand(InteractionHand.MAIN_HAND, lead);
        helper.assertTrue(
                robot.interact(owner, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(),
                "A lead is accepted");
        helper.assertTrue(
                robot.isLeashed() && robot.getLeashHolder() == owner,
                "The lead ties the companion to the owner");
        helper.assertTrue(lead.isEmpty(), "The lead is used up");
        helper.assertTrue(
                robot.getMode() == EnumRobotMode.FOLLOW,
                "Using a name tag and a lead leaves the mode alone");
        robot.dropLeash();
        helper.assertTrue(!robot.isLeashed(), "The lead comes off");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 300)
    public static void companionBoardsBoatsAndStopsWorkingWhileRiding(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final ChestBlockEntity input =
                chest(
                        helper,
                        new BlockPos(1, 1, 1),
                        Blocks.COPPER_CHEST.weathering().unaffected(),
                        new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final Boat boat = helper.spawn(EntityTypes.OAK_BOAT, CHASSIS);
        helper.startSequence()
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        robot.getVehicle() == boat,
                                        "A boat picks the companion up like any mob"))
                .thenExecute(() -> robot.setMode(EnumRobotMode.WORK))
                .thenExecuteAfter(
                        RIDE_WAIT_TICKS,
                        () -> {
                            helper.assertTrue(robot.isPassenger(), "It keeps its seat");
                            helper.assertTrue(
                                    count(input, Items.OAK_PLANKS) == GROUP_COUNT,
                                    "A riding companion does not leave to work");
                        })
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void boardingEndsTheTaskInHand(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(
                helper,
                INPUT_CHEST,
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 5), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        robot.setNoAi(true);
        robot.setMode(EnumRobotMode.WORK);
        final RobotWorkGoal goal = new RobotWorkGoal(robot);
        helper.assertTrue(goal.canUse(), "There are planks to sort");
        goal.start();
        helper.assertTrue(goal.canContinueToUse(), "It keeps sorting on foot");
        robot.startRiding(helper.spawn(EntityTypes.OAK_BOAT, CHASSIS), true, false);
        helper.assertTrue(robot.isPassenger(), "It sits in the boat");
        helper.assertFalse(goal.canContinueToUse(), "It stops sorting once it rides");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void companionRidesMinecarts(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final Minecart cart = helper.spawn(EntityTypes.MINECART, new BlockPos(5, 1, 5));
        helper.assertTrue(robot.startRiding(cart), "The companion can board a minecart");
        helper.assertTrue(
                cart.getPassengers().contains(robot) && robot.isPassenger(), "The cart carries it");
        robot.stopRiding();
        helper.assertTrue(!robot.isPassenger(), "It can step off again");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 300)
    public static void sculkSensorsHearTheCompanionEat(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final BlockPos sensor = new BlockPos(6, 1, 6);
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        robot.setMode(EnumRobotMode.STAY);
        helper.setBlock(sensor, Blocks.SCULK_SENSOR);
        helper.succeedWhen(
                () -> {
                    // A sensor that heard something else is deaf for two seconds: eat again.
                    if (helper.getBlockState(sensor).getValue(SculkSensorBlock.PHASE)
                            == SculkSensorPhase.INACTIVE) {
                        robot.setHealth(LOW_HEALTH);
                        owner.setItemInHand(
                                InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
                        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
                    }
                    helper.assertBlockProperty(
                            sensor, SculkSensorBlock.PHASE, SculkSensorPhase.ACTIVE);
                    helper.assertTrue(
                            helper.getBlockEntity(sensor, SculkSensorBlockEntity.class)
                                            .getLastVibrationFrequency()
                                    == EAT_VIBRATION_FREQUENCY,
                            "The sensor heard eating");
                });
    }

    // ---- polish: statistics and progression
    // ----------------------------------------------------------------------

    @ServerGameTest(maxTicks = 100)
    public static void progressionAdvancementsAndStatsAreAwarded(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        owner.getAdvancements().reload(helper.getLevel().getServer().getAdvancements());
        for (final String path :
                List.of(
                        "root",
                        "robot_core",
                        "assemble",
                        "feed",
                        "defend",
                        "fetch",
                        "dye",
                        "recipes/robot_core",
                        "recipes/repair_robot_core")) {
            helper.assertTrue(
                    helper.getLevel().getServer().getAdvancements().get(RoboBuddy.id(path)) != null,
                    "The server must load advancement " + path);
        }
        helper.setBlock(CHASSIS, Blocks.IRON_BLOCK);
        RobotAssembly.assemble(
                helper.getLevel(),
                helper.absolutePos(CHASSIS),
                Direction.SOUTH,
                owner,
                new ItemStack(ModItems.ROBOT_CORE));
        final RobotEntity robot = onlyRobot(helper);
        helper.assertTrue(
                owner.getStats().getValue(Stats.CUSTOM, ModStats.ROBOTS_ASSEMBLED) == 1,
                "Assembling counts in the statistics");
        helper.assertTrue(
                advancementDone(owner, helper, "assemble"), "Assembling earns its advancement");

        robot.setHealth(LOW_HEALTH);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                owner.getStats().getValue(Stats.CUSTOM, ModStats.ORES_FED) == 1,
                "Feeding counts in the statistics");
        helper.assertTrue(advancementDone(owner, helper, "feed"), "Feeding earns its advancement");

        owner.setItemInHand(InteractionHand.MAIN_HAND, dyeStack(DyeColor.RED, 1));
        robot.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                owner.getStats().getValue(Stats.CUSTOM, ModStats.ROBOTS_DYED) == 1,
                "Dyeing counts in the statistics");
        helper.assertTrue(advancementDone(owner, helper, "dye"), "Dyeing earns its advancement");

        final Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(5, 1, 5));
        zombie.hurtServer(
                helper.getLevel(),
                helper.getLevel().damageSources().mobAttack(robot),
                Float.MAX_VALUE);
        helper.assertTrue(
                owner.getStats().getValue(Stats.CUSTOM, ModStats.MOBS_DEFEATED) == 1,
                "A defeated mob counts in the statistics");
        helper.assertTrue(
                advancementDone(owner, helper, "defend"), "Defending earns its advancement");
        helper.assertTrue(!advancementDone(owner, helper, "fetch"), "Nothing was fetched yet");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void pickingUpTheIngredientsUnlocksTheRecipe(final GameTestHelper helper) {
        final ServerPlayer player = mockOwner(helper);
        player.getAdvancements().reload(helper.getLevel().getServer().getAdvancements());
        final ResourceKey<Recipe<?>> core =
                ResourceKey.create(Registries.RECIPE, RoboBuddy.id("robot_core"));
        helper.assertTrue(!player.getRecipeBook().contains(core), "The recipe starts out locked");
        for (final Item ingredient :
                List.of(
                        Items.AMETHYST_SHARD,
                        Items.REDSTONE_BLOCK,
                        Items.IRON_BLOCK,
                        Items.DIAMOND,
                        Items.COPPER_INGOT,
                        Items.GLOWSTONE)) {
            final ItemStack stack = new ItemStack(ingredient);
            player.getInventory().add(stack.copy());
            CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
        }
        helper.assertTrue(
                player.getRecipeBook().contains(core),
                "Whoever has had all ingredients knows the Robot Core recipe");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 400)
    public static void workRewardsTheOwner(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        owner.getAdvancements().reload(helper.getLevel().getServer().getAdvancements());
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        final ChestBlockEntity planks =
                chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        robot.setMode(EnumRobotMode.WORK);
        helper.succeedWhen(
                () -> {
                    helper.assertTrue(
                            count(planks, Items.OAK_PLANKS) == 1 + GROUP_COUNT,
                            "Planks are sorted");
                    helper.assertTrue(
                            owner.getStats().getValue(Stats.CUSTOM, ModStats.ITEMS_FETCHED)
                                    == GROUP_COUNT,
                            "Every fetched item is counted");
                    helper.assertTrue(
                            owner.getStats().getValue(Stats.CUSTOM, ModStats.ITEMS_DELIVERED)
                                    == GROUP_COUNT,
                            "Every delivered item is counted");
                    helper.assertTrue(
                            advancementDone(owner, helper, "fetch"),
                            "Fetching earns its advancement");
                });
    }

    // ---- Phase 1 review gaps: container changes, unreachable targets, permissions
    // ---------------

    @ServerGameTest(maxTicks = 400)
    public static void flicksLeverAndPutsItBackWhenAllIsDone(final GameTestHelper helper) {
        final ConnectedPlayer owner = connectedPlayer(helper);
        final BlockPos lever = leverBesideWork(helper, owner, false);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(lever, LeverBlock.POWERED, true))
                .thenExecuteFor(
                        LEVER_ON_TICKS,
                        () -> helper.assertBlockProperty(lever, LeverBlock.POWERED, true))
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        isTranslation(
                                                lastOverlay(owner.channel()),
                                                "robobuddy.message.done"),
                                        "The work is done"))
                .thenExecuteFor(
                        QUIET_TICKS,
                        () -> helper.assertBlockProperty(lever, LeverBlock.POWERED, false))
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 400)
    public static void putsAnInterruptedLeverBack(final GameTestHelper helper) {
        final BlockPos lever = leverBesideWork(helper, connectedPlayer(helper), true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(lever, LeverBlock.POWERED, false))
                .thenExecute(
                        () ->
                                helper.getEntities(ModEntities.ROBOT)
                                        .getFirst()
                                        .setMode(EnumRobotMode.STAY))
                .thenExecuteAfter(
                        2, () -> helper.assertBlockProperty(lever, LeverBlock.POWERED, true))
                .thenExecuteFor(
                        QUIET_TICKS,
                        () -> helper.assertBlockProperty(lever, LeverBlock.POWERED, true))
                .thenSucceed();
    }

    /** A companion at work beside a chest with a lever, which is returned. */
    private static BlockPos leverBesideWork(
            final GameTestHelper helper, final ConnectedPlayer owner, final boolean powered) {
        floor(helper);
        chest(
                helper,
                new BlockPos(1, 1, 1),
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final BlockPos lever = new BlockPos(7, 1, 3);
        helper.setBlock(
                lever,
                Blocks.LEVER
                        .defaultBlockState()
                        .setValue(LeverBlock.FACE, AttachFace.FLOOR)
                        .setValue(LeverBlock.POWERED, powered));
        ownedRobot(helper, CHASSIS, owner.player()).setMode(EnumRobotMode.WORK);
        return lever;
    }

    private static FetchTask stillFetch(
            final GameTestHelper helper, final RobotEntity robot, final WorkContext[] context) {
        robot.setMode(EnumRobotMode.STAY);
        context[0] = new WorkContext(robot, helper.getLevel());
        return new FetchTask(context[0]);
    }

    @ServerGameTest(maxTicks = 100)
    public static void fetchEndsWhenTheChestVanishesBeforeOpening(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(
                helper,
                INPUT_CHEST,
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 5), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final WorkContext[] context = new WorkContext[1];
        final FetchTask task = stillFetch(helper, robot, context);
        helper.assertTrue(task.start(), "The robot starts toward the input chest");
        helper.destroyBlock(INPUT_CHEST);
        helper.assertTrue(task.tick(), "The visit ends when the chest is gone");
        helper.assertTrue(robot.getInventory().isEmpty(), "Nothing was taken from thin air");
        helper.assertTrue(
                droppedCount(helper, Items.OAK_PLANKS) == GROUP_COUNT,
                "The broken chest's items are all still there");
        helper.assertTrue(
                context[0].isBlocked(helper.absolutePos(INPUT_CHEST)),
                "The spot is blocked so the robot does not return at once");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void fetchStopsWhenTheChestVanishesBeforeTheTransfer(
            final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(
                helper,
                INPUT_CHEST,
                Blocks.COPPER_CHEST.weathering().unaffected(),
                new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 5), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final WorkContext[] context = new WorkContext[1];
        final FetchTask task = stillFetch(helper, robot, context);
        helper.assertTrue(task.start(), "The robot starts toward the input chest");
        final int beforeTransfer = WorkContext.CONTAINER_INTERACT_TICKS / 2 - 1;
        for (int tick = 0; tick < beforeTransfer; tick++) {
            helper.assertTrue(!task.tick(), "The visit is still going at tick " + tick);
        }
        helper.destroyBlock(INPUT_CHEST);
        helper.assertTrue(task.tick(), "The visit ends instead of moving items");
        helper.assertTrue(robot.getInventory().isEmpty(), "Nothing moves out of a gone chest");
        helper.assertTrue(
                droppedCount(helper, Items.OAK_PLANKS) == GROUP_COUNT,
                "No item is lost with the chest");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void fetchTakesOnlyWhatRemainsOfASplitDoubleChest(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final BlockPos left = INPUT_CHEST;
        final BlockPos right = new BlockPos(5, 1, 3);
        final BlockState copper =
                Blocks.COPPER_CHEST
                        .weathering()
                        .unaffected()
                        .defaultBlockState()
                        .setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(left, copper.setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(right, copper.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        helper.getBlockEntity(left, ChestBlockEntity.class)
                .setItem(0, new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        helper.getBlockEntity(right, ChestBlockEntity.class)
                .setItem(0, new ItemStack(Items.OAK_PLANKS, GROUP_COUNT));
        chest(helper, new BlockPos(6, 1, 5), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        final WorkContext[] context = new WorkContext[1];
        final FetchTask task = stillFetch(helper, robot, context);
        helper.assertTrue(task.start(), "The robot starts toward the double chest");
        final boolean leftIsTarget =
                ContainerScanner.targetAt(helper.getLevel(), helper.absolutePos(left)) != null;
        helper.destroyBlock(leftIsTarget ? right : left);
        runToEnd(helper, task);
        helper.assertTrue(
                robot.getInventory().countItem(Items.OAK_PLANKS) <= GROUP_COUNT,
                "Only the surviving half can be taken from, got "
                        + robot.getInventory().countItem(Items.OAK_PLANKS));
        final int surviving =
                count(
                        helper.getBlockEntity(leftIsTarget ? left : right, ChestBlockEntity.class),
                        Items.OAK_PLANKS);
        helper.assertTrue(
                robot.getInventory().countItem(Items.OAK_PLANKS)
                                + surviving
                                + droppedCount(helper, Items.OAK_PLANKS)
                        == 2 * GROUP_COUNT,
                "Every plank is still somewhere: pouch "
                        + robot.getInventory().countItem(Items.OAK_PLANKS)
                        + " chest "
                        + surviving
                        + " dropped "
                        + droppedCount(helper, Items.OAK_PLANKS));
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void pickupBlocksAnUnreachableDropAndMovesOn(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        chest(helper, new BlockPos(6, 1, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS));
        final BlockPos sealedCell = new BlockPos(5, 1, 4);
        seal(helper, sealedCell, Blocks.STONE);
        final ItemEntity sealed =
                helper.spawnItem(Items.OAK_PLANKS, Vec3.atBottomCenterOf(sealedCell));
        sealed.setNoPickUpDelay();
        final ItemEntity reachable = helper.spawnItem(Items.OAK_PLANKS, new BlockPos(1, 1, 6));
        reachable.setNoPickUpDelay();
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        robot.setMode(EnumRobotMode.STAY);
        final WorkContext context = new WorkContext(robot, helper.getLevel());
        final PickupTask first = new PickupTask(context);
        if (first.start()) {
            runToEnd(helper, first);
        }
        helper.assertTrue(
                context.isBlocked(sealed.blockPosition()), "The unreachable drop is given up on");
        helper.assertTrue(!sealed.isRemoved(), "It is left where it lies");
        robot.teleportTo(reachable.getX(), reachable.getY(), reachable.getZ() - 1.0);
        final PickupTask second = new PickupTask(context);
        helper.assertTrue(second.start(), "Other work goes on past the blocked drop");
        runToEnd(helper, second);
        helper.assertTrue(
                reachable.isRemoved() && robot.getInventory().countItem(Items.OAK_PLANKS) >= 1,
                "The reachable drop is collected");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 100)
    public static void harvestBlocksAnUnreachableCropAndMovesOn(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer owner = mockOwner(helper);
        final BlockPos sealedCrop = new BlockPos(5, 1, 5);
        seal(helper, sealedCrop, Blocks.GLASS);
        helper.setBlock(sealedCrop.below(), Blocks.FARMLAND);
        helper.setBlock(
                sealedCrop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, MATURE_AGE));
        final BlockPos open = new BlockPos(1, 1, 6);
        helper.setBlock(open.below(), Blocks.FARMLAND);
        helper.setBlock(open, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, MATURE_AGE));
        final RobotEntity robot = ownedRobot(helper, CHASSIS, owner);
        robot.getInventory().addItem(new ItemStack(Items.WHEAT_SEEDS));
        robot.setMode(EnumRobotMode.STAY);
        final WorkContext context = new WorkContext(robot, helper.getLevel());
        final HarvestTask first = new HarvestTask(context);
        if (first.start()) {
            runToEnd(helper, first);
        }
        helper.assertTrue(
                context.isBlocked(helper.absolutePos(sealedCrop)),
                "The unreachable crop is given up on");
        helper.assertBlockProperty(sealedCrop, CropBlock.AGE, MATURE_AGE);
        final Vec3 beside = helper.absoluteVec(Vec3.atBottomCenterOf(open.north()));
        robot.teleportTo(beside.x, beside.y, beside.z);
        final HarvestTask second = new HarvestTask(context);
        helper.assertTrue(second.start(), "Other work goes on past the blocked crop");
        runToEnd(helper, second);
        helper.assertBlockProperty(open, CropBlock.AGE, 0);
        helper.succeed();
    }

    private static void useCoreOnChassis(
            final GameTestHelper helper, final ServerPlayer player, final ItemStack core) {
        helper.setBlock(CHASSIS, Blocks.IRON_BLOCK);
        player.setItemInHand(InteractionHand.MAIN_HAND, core);
        final BlockPos absolute = helper.absolutePos(CHASSIS);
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
        helper.assertTrue(!result.consumesAction(), "The core is refused: " + result);
        helper.assertTrue(core.getCount() == 1, "A refused core stays in the hand");
        helper.assertBlockPresent(Blocks.IRON_BLOCK, CHASSIS);
        helper.assertTrue(
                helper.getLevel()
                        .getEntitiesOfClass(RobotEntity.class, helper.getBounds().inflate(1.0))
                        .isEmpty(),
                "No companion is assembled");
    }

    @ServerGameTest(maxTicks = 100)
    public static void assemblyHonoursBuildAndInteractionPermissions(final GameTestHelper helper) {
        floor(helper);
        final ServerPlayer adventurer =
                (ServerPlayer) helper.makeMockServerPlayer(GameType.ADVENTURE);
        useCoreOnChassis(helper, adventurer, new ItemStack(ModItems.ROBOT_CORE));

        final ServerPlayer builder = mockOwner(helper);
        final WorldBorder border = helper.getLevel().getWorldBorder();
        final double centerX = border.getCenterX();
        final double centerZ = border.getCenterZ();
        final double size = border.getSize();
        final Vec3 chassis = Vec3.atCenterOf(helper.absolutePos(CHASSIS));
        try {
            border.setSize(1.0);
            border.setCenter(chassis.x + BORDER_OFFSET, chassis.z + BORDER_OFFSET);
            useCoreOnChassis(helper, builder, new ItemStack(ModItems.ROBOT_CORE));
        } finally {
            border.setCenter(centerX, centerZ);
            border.setSize(size);
        }
        helper.succeed();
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
