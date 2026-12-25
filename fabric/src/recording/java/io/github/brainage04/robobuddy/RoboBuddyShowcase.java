package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.ClientGameTestAdvancements;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCrafting;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.InputOverlay;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The showcase film: one player on a dedicated server, in first person, so the companion's face is
 * in view.
 *
 * <p>The yard first stands without a companion, then the same yard with one at work. Everything is
 * within a few chunks, so no scene loads another.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class RoboBuddyShowcase {
    /** A mood, its name for players and when it shows (RobotEntity.computeEmotion). */
    private record Mood(EnumRobotEmotion emotion, String name, String when) {}

    private static final List<Mood> MOODS =
            List.of(
                    new Mood(EnumRobotEmotion.IDLE_BLINK, "Idle", "nothing to do"),
                    new Mood(EnumRobotEmotion.HAPPY, "Happy", "you are back"),
                    new Mood(EnumRobotEmotion.CURIOUS, "Curious", "someone is near"),
                    new Mood(EnumRobotEmotion.FOCUSED_WORKING, "Working", "sorts or farms"),
                    new Mood(EnumRobotEmotion.COMBAT_ALERT, "Angry", "sees a monster"),
                    new Mood(EnumRobotEmotion.WORRIED_LOW_HP, "Worried", "low health"),
                    new Mood(EnumRobotEmotion.SLEEPY, "Sleepy", "left in Stay"),
                    new Mood(EnumRobotEmotion.EATING_ORE, "Eating", "you heal it"),
                    new Mood(EnumRobotEmotion.HURT, "Hurt", "just took damage"));

    private static final float NORTH = 180.0F;
    private static final float WEST = 90.0F;
    private static final float SOUTH = 0.0F;

    // The vignette starts fully dark on joining and fades by 1% a tick (Hud.java:1057).
    private static final int VIGNETTE_FADE_TICKS = 300;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int RENDER_IDLE_TICKS = 5;
    private static final double HORIZON = 100.0D;

    private static final int SCENE_SETTLE_TICKS = 8;

    private static final int SCENE_START_TICKS = 6;
    private static final int READ_TICKS = 25;
    private static final int TURN_TICKS = 12;

    /** Less than half a degree off. */
    private static final double FACING = 0.99997D;

    private static final int ACTION_TIMEOUT_TICKS = 100;
    private static final int STROLL_TIMEOUT_TICKS = 400;
    private static final int WORK_TIMEOUT_TICKS = 900;

    /** Until the smoke of a death is gone. */
    private static final int SMOKE_TICKS = 45;

    private static final int FIGHT_TIMEOUT_TICKS = 400;
    private static final int MESSAGE_READ_TICKS = 50;

    /** How long the game shows a message above the hotbar (Hud.setOverlayMessage). */
    private static final int MESSAGE_SHOWN_TICKS = 60;

    /** The recorder keeps a clicked button lit for 0.7 seconds. */
    private static final int CLICK_SHOWN_TICKS = 15;

    private static final double YARD_SOUTH = 16.5D;

    /** South of the yard, so no scene clears it away. It has been in Stay since the crafting. */
    private static final Vec3 SLEEPER = new Vec3(6.5D, 0.0D, 17.6D);

    private static final Vec3 SLEEPER_VIEW = SLEEPER.add(0.0D, 0.0D, -4.5D);

    private static final int FOREVER_TICKS = 1_000_000;

    /** The crafting menu holds the result, the nine grid cells, then the main inventory. */
    private static final int FIRST_INVENTORY_MENU_SLOT = 10;

    private static final int FIRST_HOTBAR_MENU_SLOT = 37;

    private static final int FIRST_INVENTORY_SLOT = 9;

    /** Where the player crafts, and the row of ingredients on the way there. */
    private static final double TABLE_X = 11.0D;

    private static final double TABLE_Z = 9.9D;
    private static final double FIRST_INGREDIENT_X = 8.6D;

    /** Far enough apart to be picked up one after the other, in the order of the grid. */
    private static final double INGREDIENT_SPACING = 0.45D;

    private static final float LOW_HEALTH = 5.0F;
    private static final double HEALTH_SPACING = 1.5D;
    private static final double LABEL_HEIGHT = 1.7D;
    private static final int INGOTS = 3;
    private static final int SORTED_ITEMS = 16;
    private static final double ROBOT_FACE_HEIGHT = 0.9D;
    private static final double FACE_SPACING = 1.3D;
    private static final double WALK_STOP_DISTANCE = 0.4D;
    private static final double NEAR_SLEEPER = 2.2D;
    private static final double FOLLOW_DISTANCE = 10.0D;
    private static final double LAST_FACE_X = 11.4D;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final int floor;
    private final BlockPos input;
    private final BlockPos planksChest;
    private final BlockPos stoneChest;
    private final BlockPos wheatChest;
    private final BlockPos button;
    private final BlockPos bell;
    private final BlockPos table;
    private final BlockPos chassis;
    private final BlockPos dispenser;
    private final AABB yard;
    private RobotEntity sleeper;
    private boolean keyboardHidden;

    private RoboBuddyShowcase(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int floor) {
        this.context = context;
        this.server = server;
        this.floor = floor;
        this.input = new BlockPos(5, floor, 3);
        this.planksChest = new BlockPos(7, floor, 3);
        this.stoneChest = new BlockPos(9, floor, 3);
        this.wheatChest = new BlockPos(11, floor, 3);
        this.button = new BlockPos(12, floor, 3);
        this.bell = new BlockPos(13, floor, 3);
        this.table = new BlockPos(13, floor, 9);
        this.chassis = new BlockPos(13, floor, 11);
        this.dispenser = new BlockPos(2, floor, 13);
        this.yard = new AABB(-24, floor - 4, -24, 40, floor + 16, YARD_SOUTH);
    }

    public static void run(final ClientGameTestContext context) {
        final int[] floor = new int[1];
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "RoboBuddy recording GameTest",
                server ->
                        server.runOnServer(
                                minecraftServer -> {
                                    final ServerLevel level = minecraftServer.overworld();
                                    floor[0] =
                                            level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
                                    prepareWorld(minecraftServer);
                                    new RoboBuddyShowcase(context, server, floor[0])
                                            .buildYard(level);
                                }),
                server -> new RoboBuddyShowcase(context, server, floor[0]).film());
    }

    private static void prepareWorld(final MinecraftServer server) {
        // film-setting: the whole film is at one time of day
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), "time set noon");
        // film-setting: the whole film is at one time of day
        server.getGameRules().set(GameRules.ADVANCE_TIME, false, server);
        server.getGameRules().set(GameRules.SPAWN_MOBS, false, server);
        server.getGameRules().set(GameRules.RESPAWN_RADIUS, 0, server);
        server.getGameRules().set(GameRules.LOCATOR_BAR, false, server);
    }

    private void buildYard(final ServerLevel level) {
        level.setBlockAndUpdate(this.table, Blocks.CRAFTING_TABLE.defaultBlockState());
        this.resetWork(level);
    }

    /** A mix in the copper chest, one item to match in two chests, an empty one and ripe wheat. */
    private void resetWork(final ServerLevel level) {
        this.placeChest(
                level,
                this.input,
                Blocks.COPPER_CHEST.weathering().unaffected().defaultBlockState(),
                new ItemStack(Items.OAK_PLANKS, SORTED_ITEMS),
                new ItemStack(Items.COBBLESTONE, SORTED_ITEMS));
        this.placeChest(
                level,
                this.planksChest,
                Blocks.CHEST.defaultBlockState(),
                new ItemStack(Items.OAK_PLANKS));
        this.placeChest(
                level,
                this.stoneChest,
                Blocks.CHEST.defaultBlockState(),
                new ItemStack(Items.COBBLESTONE));
        this.placeChest(level, this.wheatChest, Blocks.CHEST.defaultBlockState());
        final CropBlock wheat = (CropBlock) Blocks.WHEAT;
        for (final BlockPos crop : this.crops()) {
            level.setBlockAndUpdate(
                    crop.below(),
                    Blocks.FARMLAND
                            .defaultBlockState()
                            .setValue(BlockStateProperties.MOISTURE, FarmlandBlock.MAX_MOISTURE));
            level.setBlockAndUpdate(crop, wheat.getStateForAge(wheat.getMaxAge()));
        }
    }

    private List<BlockPos> crops() {
        return List.of(
                new BlockPos(2, this.floor, 6),
                new BlockPos(3, this.floor, 6),
                new BlockPos(4, this.floor, 6));
    }

    private void placeChest(
            final ServerLevel level,
            final BlockPos pos,
            final BlockState state,
            final ItemStack... items) {
        level.setBlockAndUpdate(
                pos, state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        final Container chest = (Container) level.getBlockEntity(pos);
        chest.clearContent();
        for (int slot = 0; slot < items.length; slot++) {
            chest.setItem(slot, items[slot]);
        }
    }

    private void film() {
        this.context.waitTicks(VIGNETTE_FADE_TICKS);
        this.drawAround();
        this.filmYardWithoutRobot();
        this.filmBuilding();
        this.filmModes();
        this.filmWork();
        this.filmFights();
        this.filmDye();
        this.filmRepair();
        this.filmFaces();
    }

    /** A chunk is first drawn when the camera turns to it, so it turns once before the film. */
    private void drawAround() {
        final Vec3 eye = this.context.computeOnClient(client -> client.player.getEyePosition());
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            ClientGameTestPlayerActions.lookAt(this.context, eye.relative(side, HORIZON));
            ClientGameTestWaits.waitForWholeView(
                    this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        }
    }

    private void filmYardWithoutRobot() {
        this.scene(
                "without",
                "No companion yet",
                "The copper chest holds a mix, then come planks, cobblestone and an empty chest",
                this::placeAtChests,
                () -> {
                    this.onPlayer(
                            player -> {
                                check(
                                        this.robots(player.level()).isEmpty(),
                                        "The yard must have no companion yet");
                                check(
                                        this.count(player, this.input, Items.OAK_PLANKS)
                                                        == SORTED_ITEMS
                                                && this.count(player, this.input, Items.COBBLESTONE)
                                                        == SORTED_ITEMS,
                                        "Mixed items must wait in the copper chest");
                                check(
                                        this.crops().stream()
                                                .allMatch(crop -> this.isRipe(player, crop)),
                                        "The wheat must be ripe");
                            });
                    this.openChests();
                });
    }

    /** Where every chest is within reach. */
    private void placeAtChests(final ServerPlayer player) {
        this.place(player, this.at(8.5D, 5.8D), Vec3.atCenterOf(this.input));
    }

    private void openChests() {
        ClientGameTestStages.allowTurn(this.context, "Every chest is opened");
        for (final BlockPos chest :
                List.of(this.input, this.planksChest, this.stoneChest, this.wheatChest)) {
            this.turnTowards(Vec3.atCenterOf(chest), TURN_TICKS);
            ClientGameTestPlayerActions.useOnBlock(this.context, chest);
            this.context.waitForScreen(AbstractContainerScreen.class);
            this.rest(READ_TICKS);
            this.context.getInput().pressKey(options -> options.keyInventory);
            this.context.waitFor(client -> client.gui.screen() == null);
        }
    }

    private void filmBuilding() {
        this.scene(
                "craft",
                "Craft a Robot Core",
                "Amethyst, redstone, iron, diamond, copper and glowstone",
                player -> {
                    player.getInventory().clearContent();
                    this.place(
                            player,
                            this.at(FIRST_INGREDIENT_X - 1.6D, TABLE_Z),
                            this.at(TABLE_X, TABLE_Z).add(0.0D, player.getEyeHeight(), 0.0D));
                    this.layOut(
                            player.level(),
                            new ItemStack(Items.AMETHYST_SHARD, 2),
                            new ItemStack(Items.REDSTONE_BLOCK),
                            new ItemStack(Items.IRON_BLOCK, 2),
                            new ItemStack(Items.DIAMOND),
                            new ItemStack(Items.COPPER_INGOT, 2),
                            new ItemStack(Items.GLOWSTONE));
                    this.sleeper =
                            this.add(
                                    player,
                                    SLEEPER.add(0.0D, this.floor, 0.0D),
                                    EnumRobotMode.STAY,
                                    NORTH);
                    this.sleeper.setNoAi(true); // it keeps facing the camera
                    player.level()
                            .setBlockAndUpdate(this.chassis, Blocks.IRON_BLOCK.defaultBlockState());
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The crafting table is on the other side of the yard");
                    ClientGameTestStages.allowWalk(
                            this.context, "Picking the first ingredient up earns an advancement");
                    ClientGameTestStages.allowTurn(
                            this.context, "The ingredients are ahead, the table is lower");
                    this.walk(this.at(TABLE_X, TABLE_Z));
                    this.craft(
                            List.of(
                                    List.of(1, 3),
                                    List.of(2),
                                    List.of(4, 6),
                                    List.of(5),
                                    List.of(7, 9),
                                    List.of(8)),
                            FIRST_HOTBAR_MENU_SLOT,
                            ModItems.ROBOT_CORE);
                });
        this.scene(
                "assemble",
                "Build your companion",
                "Use the core on an iron or copper block",
                _ -> {},
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The player goes on where the crafting ended");
                    this.assemble();
                });
    }

    private void filmModes() {
        this.scene(
                "stay",
                "Stay",
                "Click it with an empty hand and it waits where it is",
                player -> {
                    this.placeAtRobot(player);
                    this.spawn(player, this.at(3.3D, 13.5D), EnumRobotMode.FOLLOW, -WEST)
                            .setNoAi(true); // it keeps facing the camera
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The companion stands clear of the crafting corner");
                    this.useRobot();
                    this.assertMode(EnumRobotMode.STAY);
                });
        this.scene(
                "sleep",
                "Asleep",
                "Left alone in Stay it falls asleep, and it wakes when you come close",
                player ->
                        this.place(
                                player,
                                SLEEPER_VIEW.add(0.0D, this.floor, 0.0D),
                                this.face(this.sleeper.position())),
                () -> {
                    this.onPlayer(
                            player -> check(this.sleeper.isRobotSleeping(), "It must be asleep"));
                    ClientGameTestStages.allowNewStart(
                            this.context, "This companion was left alone long enough to sleep");
                    ClientGameTestStages.allowWalk(
                            this.context, "It wakes when its owner comes close");
                    final Vec3 face = this.robotFace(this.sleeper.getId());
                    this.context.getInput().holdKey(options -> options.keyUp);
                    this.context.waitFor(
                            client -> client.player.position().distanceTo(face) < NEAR_SLEEPER,
                            ACTION_TIMEOUT_TICKS);
                    this.context.getInput().releaseKey(options -> options.keyUp);
                    this.awaitServer(
                            player -> !this.sleeper.isRobotSleeping(),
                            ACTION_TIMEOUT_TICKS,
                            "the companion wakes");
                });
        this.scene(
                "follow",
                "Follow",
                "It walks after you",
                player -> {
                    this.hold(player, ItemStack.EMPTY);
                    this.place(
                            player,
                            this.at(10.0D, 13.5D),
                            this.at(12.0D, 13.5D).add(0.0D, player.getEyeHeight(), 0.0D));
                    this.sleeper.discard();
                    // It waits for the scene to start.
                    this.spawn(player, this.at(12.0D, 13.5D), EnumRobotMode.FOLLOW, WEST)
                            .setNoAi(true);
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "Walking away needs the length of the yard");
                    ClientGameTestStages.allowWalk(
                            this.context, "It can only follow someone who walks");
                    this.onPlayer(player -> this.robot(player).setNoAi(false));
                    ClientGameTestPlayerActions.walkAwayFrom(
                            this.context, this.face(this.at(12.0D, 13.5D)), FOLLOW_DISTANCE);
                    this.awaitServer(
                            player -> this.robot(player).distanceTo(player) < 4.0F,
                            ACTION_TIMEOUT_TICKS,
                            "the companion catches up");
                });
    }

    private void filmWork() {
        this.scene(
                "work",
                "Work",
                "It sorts the copper chest, harvests the wheat, and says when it's done",
                player -> {
                    this.resetWork(player.level());
                    this.place(player, this.at(6.5D, 10.0D), this.face(this.at(6.5D, 7.7D)));
                    this.spawn(player, this.at(6.5D, 7.7D), EnumRobotMode.STAY, SOUTH);
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The view has all chests and the wheat in it");
                    this.useRobot();
                    this.assertMode(EnumRobotMode.WORK);
                    this.hideKeyboard();
                    this.awaitServer(
                            player ->
                                    this.count(player, this.planksChest, Items.OAK_PLANKS)
                                                    > SORTED_ITEMS
                                            && this.count(
                                                            player,
                                                            this.stoneChest,
                                                            Items.COBBLESTONE)
                                                    > SORTED_ITEMS
                                            && this.crops().stream()
                                                    .noneMatch(crop -> this.isRipe(player, crop))
                                            && this.robot(player).getEmotion()
                                                    == EnumRobotEmotion.HAPPY,
                            WORK_TIMEOUT_TICKS,
                            "the companion sorts, harvests and says that it's done");
                    this.rest(MESSAGE_READ_TICKS);
                });
        this.scene(
                "sorted",
                "All sorted",
                "Planks to planks, cobblestone to cobblestone, and the wheat into the empty chest",
                player -> {
                    this.placeAtChests(player);
                    this.spawn(player, this.at(2.2D, 4.8D), EnumRobotMode.WORK, SOUTH)
                            .setNoAi(true); // clear of the chests, which the player opens
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The chests are opened from the spot of the first scene");
                    this.onPlayer(
                            player ->
                                    check(
                                            this.count(player, this.planksChest, Items.OAK_PLANKS)
                                                            == SORTED_ITEMS + 1
                                                    && this.count(
                                                                    player,
                                                                    this.stoneChest,
                                                                    Items.COBBLESTONE)
                                                            == SORTED_ITEMS + 1
                                                    && this.count(
                                                                    player,
                                                                    this.wheatChest,
                                                                    Items.WHEAT)
                                                            == this.crops().size(),
                                            "Each chest must hold all items of its kind"));
                    this.openChests();
                });
        this.scene(
                "button",
                "It can call you",
                "When all work is done, it presses a button beside a chest, here for a bell",
                player -> {
                    final ServerLevel level = player.level();
                    this.placeChest(
                            level,
                            this.input,
                            Blocks.COPPER_CHEST.weathering().unaffected().defaultBlockState(),
                            new ItemStack(Items.WHEAT, SORTED_ITEMS));
                    level.setBlockAndUpdate(
                            this.button,
                            Blocks.STONE_BUTTON
                                    .defaultBlockState()
                                    .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
                    level.setBlockAndUpdate(this.bell, Blocks.BELL.defaultBlockState());
                    this.placeBehindRobot(player, this.at(9.5D, 6.4D));
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The button and the bell are on the other side");
                    this.useRobot();
                    this.hideKeyboard();
                    this.awaitServer(
                            player ->
                                    player.level()
                                            .getBlockState(this.bell)
                                            .getValue(BlockStateProperties.POWERED),
                            WORK_TIMEOUT_TICKS,
                            "the companion delivers and rings the bell");
                    this.awaitServer(
                            player ->
                                    this.robot(player).getEmotion() == EnumRobotEmotion.HAPPY,
                            ACTION_TIMEOUT_TICKS,
                            "the companion says that it's done");
                    this.rest(MESSAGE_READ_TICKS);
                });
    }

    private void filmFights() {
        this.scene(
                "guard",
                "Guard",
                "In Work it also fights monsters that come into its area",
                player -> {
                    final BlockState air = Blocks.AIR.defaultBlockState();
                    player.level().setBlockAndUpdate(this.button, air);
                    player.level().setBlockAndUpdate(this.bell, air);
                    this.placeBehindRobot(player, this.at(6.5D, 11.5D));
                    this.husk(player.level(), this.at(9.5D, 7.5D), 15.0F);
                    this.holdHusks(player, true);
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The fight needs room, away from the chests");
                    this.useRobot();
                    this.onPlayer(player -> this.holdHusks(player, false));
                    this.awaitServer(
                            player -> this.husks(player.level()).isEmpty(),
                            FIGHT_TIMEOUT_TICKS,
                            "the companion defeats the husk");
                });
        this.scene(
                "health",
                "How healthy is it?",
                "The heart beats slower and dimmer, and near the end it cracks and sparks fly",
                player -> {
                    this.hold(player, ItemStack.EMPTY);
                    this.place(
                            player,
                            this.at(5.5D, 13.5D + HEALTH_SPACING),
                            this.face(this.at(3.3D, 13.5D + HEALTH_SPACING)));
                    this.robots(player.level()).forEach(Entity::discard);
                    this.addWithHealth(player, HEALTH_SPACING, 1.0F, "Full health");
                    this.addWithHealth(player, 0.0D, 0.5F, "Half");
                    this.addWithHealth(player, -HEALTH_SPACING, 0.2F, "Nearly broken");
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The hearts are only visible from close by");
                    ClientGameTestStages.allowWalk(
                            this.context, "Each heart is seen from the front");
                    this.onPlayer(
                            player ->
                                    check(
                                            this.robots(player.level()).stream()
                                                            .filter(RobotEntity::isLowHealth)
                                                            .count()
                                                    == 1L,
                                            "Exactly one companion must be at low health"));
                    final double last = this.at(5.5D, 13.5D - HEALTH_SPACING).z;
                    this.strollRight(client -> client.player.getZ() < last);
                });
        this.scene(
                "heal",
                "Heal it with metal",
                "At low health it looks worried, and every ingot or gem helps",
                player -> {
                    this.hold(player, new ItemStack(Items.IRON_INGOT, INGOTS));
                    this.placeAtRobot(player);
                    final RobotEntity robot =
                            this.spawn(player, this.at(3.3D, 13.5D), EnumRobotMode.STAY, -WEST);
                    robot.setNoAi(true); // it keeps facing the camera
                    robot.setHealth(LOW_HEALTH);
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The last companion of the row was at its other end");
                    for (int ingot = 0; ingot < INGOTS; ingot++) {
                        if (ingot > 0) {
                            this.rest(SCENE_SETTLE_TICKS);
                        }
                        this.useRobot();
                    }
                    this.onPlayer(
                            player ->
                                    check(
                                            !this.robot(player).isLowHealth()
                                                    && player.getMainHandItem().isEmpty(),
                                            "The ingots must heal the companion"));
                });
    }

    private void filmDye() {
        this.scene(
                "dye",
                "Dye it",
                "Any dye colours its antenna and its heart",
                player -> {
                    this.hold(player, new ItemStack(Items.DYE.red()));
                    player.getInventory().setItem(1, new ItemStack(Items.DYE.lime()));
                    this.placeAtRobot(player);
                    this.spawn(player, this.at(3.3D, 13.5D), EnumRobotMode.STAY, -WEST)
                            .setNoAi(true); // it keeps facing the camera
                },
                () -> {
                    this.useRobot();
                    this.rest(READ_TICKS);
                    this.onPlayer(
                            player ->
                                    check(
                                            this.robot(player).getDye() == DyeColor.RED,
                                            "The first dye must colour the companion"));
                    this.context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
                    this.rest(SCENE_START_TICKS);
                    this.useRobot();
                    this.onPlayer(
                            player ->
                                    check(
                                            this.robot(player).getDye() == DyeColor.LIME,
                                            "The second dye must replace the first"));
                });
    }

    private void filmRepair() {
        this.context.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        this.scene(
                "broken",
                "It leaves its core",
                "A destroyed companion drops a Damaged Robot Core that nothing can burn or blow up",
                player -> {
                    this.placeBehindRobot(player, this.at(6.5D, 11.0D));
                    this.robot(player).setHealth(1.0F);
                    this.husk(player.level(), this.at(7.6D, 9.0D), 20.0F);
                    this.holdHusks(player, true);
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The fight needs room, away from the dyed companion");
                    this.useRobot();
                    this.onPlayer(player -> this.holdHusks(player, false));
                    this.awaitServer(
                            player -> !this.cores(player).isEmpty(),
                            FIGHT_TIMEOUT_TICKS,
                            "the companion drops its core");
                    this.onPlayer(player -> this.husks(player.level()).forEach(Entity::discard));
                    ClientGameTestStages.allowWalk(this.context, "The player picks the core up");
                    ClientGameTestStages.allowTurn(
                            this.context, "The core lies where the fight ended");
                    final Vec3 core =
                            this.server.computeOnServer(
                                    server -> this.cores(player(server)).getFirst().position());
                    this.turnTowards(core, TURN_TICKS);
                    this.rest(SMOKE_TICKS);
                    this.context.getInput().holdKey(options -> options.keyUp);
                    this.awaitServer(
                            player -> player.getMainHandItem().is(ModItems.DAMAGED_ROBOT_CORE),
                            ACTION_TIMEOUT_TICKS,
                            "the player holds the damaged core");
                    this.context.getInput().releaseKey(options -> options.keyUp);
                });
        this.scene(
                "repair",
                "Repair the core",
                "Craft the core with iron or copper ingots, and it is whole again",
                player -> {
                    this.stock(
                            player,
                            new ItemStack(ModItems.DAMAGED_ROBOT_CORE),
                            new ItemStack(Items.COPPER_INGOT, 2));
                    this.place(player, this.at(TABLE_X, TABLE_Z), this.tableTop());
                    player.level()
                            .setBlockAndUpdate(
                                    this.chassis,
                                    Blocks.COPPER_BLOCK
                                            .weathering()
                                            .unaffected()
                                            .defaultBlockState());
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The crafting table is on the other side of the yard");
                    this.craft(
                            List.of(List.of(1), List.of(2, 3)),
                            FIRST_INVENTORY_MENU_SLOT,
                            ModItems.ROBOT_CORE);
                });
        this.scene(
                "rebuild",
                "Back again",
                "Place the core again, this time on a copper block",
                _ -> {},
                this::assemble);
    }

    private void filmFaces() {
        this.scene(
                "dispenser",
                "Built by a dispenser",
                "Nobody owns this one until you click it with an empty hand",
                player -> {
                    this.hold(player, ItemStack.EMPTY);
                    this.place(player, this.at(5.5D, 13.5D), this.dispenserButton());
                    this.robots(player.level()).forEach(Entity::discard);
                    this.buildDispenser(player.level());
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The dispenser is on the other side of the yard");
                    ClientGameTestStages.allowTurn(
                            this.context, "The player clicks the button, then the companion");
                    ClientGameTestPlayerActions.useOnBlock(this.context, this.dispenser.above());
                    this.awaitServer(
                            player -> !this.robots(player.level()).isEmpty(),
                            ACTION_TIMEOUT_TICKS,
                            "the dispenser builds a companion");
                    // One without an owner strolls off whenever it likes.
                    this.onPlayer(player -> this.robot(player).setNoAi(true));
                    this.rest(READ_TICKS);
                    this.useRobot();
                    this.onPlayer(
                            player -> {
                                check(
                                        this.robot(player).isOwnedBy(player),
                                        "The click must claim the companion");
                                this.robot(player).setNoAi(false);
                            });
                });
        this.scene(
                "faces",
                "Every mood",
                "Its face shows how it feels",
                player -> {
                    this.hold(player, ItemStack.EMPTY);
                    this.place(
                            player,
                            this.at(1.3D, 13.0D),
                            this.at(1.3D, 10.5D).add(0.0D, 1.3D, 0.0D));
                    this.robots(player.level()).forEach(Entity::discard);
                    final BlockState air = Blocks.AIR.defaultBlockState();
                    player.level().setBlockAndUpdate(this.dispenser.above(), air);
                    player.level().setBlockAndUpdate(this.dispenser, air);
                    for (int index = 0; index < MOODS.size(); index++) {
                        final Mood mood = MOODS.get(index);
                        final Vec3 spot =
                                this.at(
                                        6.5D + (index - (MOODS.size() - 1) / 2.0D) * FACE_SPACING,
                                        10.5D);
                        final RobotEntity robot =
                                this.add(player, spot, EnumRobotMode.FOLLOW, SOUTH);
                        robot.setNoAi(true);
                        robot.express(mood.emotion(), FOREVER_TICKS);
                        this.label(player, spot, mood.name(), mood.when());
                    }
                },
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "Nine companions stand in a row of their own");
                    ClientGameTestStages.allowWalk(
                            this.context, "All nine at once would be too small to read");
                    final Set<EnumRobotEmotion> shown =
                            this.context.computeOnClient(
                                    client ->
                                            client
                                                    .level
                                                    .getEntitiesOfClass(
                                                            RobotEntity.class, this.yard)
                                                    .stream()
                                                    .map(RobotEntity::getEmotion)
                                                    .collect(Collectors.toSet()));
                    check(
                            shown.equals(Set.of(EnumRobotEmotion.values())),
                            "Every mood must have a companion, not only " + shown);
                    this.strollRight(client -> client.player.getX() > LAST_FACE_X);
                });
        this.scene(
                "advancements",
                "Advancements",
                "Each thing you do with it for the first time counts",
                player ->
                        check(
                                player
                                        .level()
                                        .getServer()
                                        .getAdvancements()
                                        .getAllAdvancements()
                                        .stream()
                                        .filter(
                                                found ->
                                                        found.id()
                                                                .getNamespace()
                                                                .equals(RoboBuddy.MOD_ID))
                                        .filter(found -> found.value().display().isPresent())
                                        .allMatch(
                                                found ->
                                                        player.getAdvancements()
                                                                .getOrStartProgress(found)
                                                                .isDone()),
                                "Every advancement of the mod must be earned in the film"),
                () -> {
                    ClientGameTestStages.allowNewStart(
                            this.context, "The player stays where the row of moods ended");
                    ClientGameTestAdvancements.show(this.context, RoboBuddy.MOD_ID);
                });
    }

    /** A dispenser with a core in it, facing an iron block, and a button on top. */
    private void buildDispenser(final ServerLevel level) {
        level.setBlockAndUpdate(this.dispenser.east(), Blocks.IRON_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(
                this.dispenser,
                Blocks.DISPENSER
                        .defaultBlockState()
                        .setValue(DispenserBlock.FACING, Direction.EAST));
        ((Container) level.getBlockEntity(this.dispenser))
                .setItem(0, new ItemStack(ModItems.ROBOT_CORE));
        level.setBlockAndUpdate(
                this.dispenser.above(),
                Blocks.STONE_BUTTON
                        .defaultBlockState()
                        .setValue(ButtonBlock.FACE, AttachFace.FLOOR));
    }

    /** Opens the crafting table, fills the grid with the mouse and takes {@code result}. */
    private void craft(
            final List<List<Integer>> cells, final int firstMenuSlot, final Item result) {
        this.turnTowards(this.tableTop(), TURN_TICKS);
        ClientGameTestPlayerActions.useOnBlock(this.context, this.table);
        this.context.waitForScreen(CraftingScreen.class);
        ClientGameTestCrafting.fillGrid(this.context, cells, firstMenuSlot);
        this.context.waitFor(
                client ->
                        ((CraftingScreen) client.gui.screen())
                                .getMenu()
                                .getResultSlot()
                                .getItem()
                                .is(result),
                ACTION_TIMEOUT_TICKS);
        this.rest(SCENE_SETTLE_TICKS);
        ClientGameTestCrafting.takeResult(this.context);
        this.context.getInput().pressKey(options -> options.keyInventory);
        this.context.waitFor(
                client -> client.gui.screen() == null && client.player.getMainHandItem().is(result),
                ACTION_TIMEOUT_TICKS);
    }

    private Vec3 tableTop() {
        return Vec3.atCenterOf(this.table).add(0.0D, 0.4D, 0.0D);
    }

    private Vec3 dispenserButton() {
        return Vec3.atBottomCenterOf(this.dispenser.above()).add(0.0D, 0.06D, 0.0D);
    }

    /** From the crafting table to the block beside it, without a step. */
    private void assemble() {
        ClientGameTestStages.allowTurn(
                this.context, "The player crafts at the table, then uses the block beside it");
        this.turnTowards(
                Vec3.atCenterOf(this.chassis.above()).subtract(0.0D, 0.5D, 0.0D), TURN_TICKS);
        ClientGameTestPlayerActions.useOnBlock(this.context, this.chassis);
        this.awaitServer(
                player -> !this.robots(player.level()).isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the core and the block become a companion");
    }

    /** Slowly past a row of companions, so that each label can be read. */
    private void strollRight(final Predicate<Minecraft> arrived) {
        this.context.getInput().holdKey(options -> options.keyShift);
        this.context.getInput().holdKey(options -> options.keyRight);
        this.context.waitFor(arrived, STROLL_TIMEOUT_TICKS);
        this.context.getInput().releaseKey(options -> options.keyRight);
        this.context.getInput().releaseKey(options -> options.keyShift);
    }

    /** Turns to {@code target} like a person, and not at all when the player looks at it. */
    private void turnTowards(final Vec3 target, final int ticks) {
        final double facing =
                this.context.computeOnClient(
                        client ->
                                target.subtract(client.player.getEyePosition())
                                        .normalize()
                                        .dot(client.player.getViewVector(1.0F)));
        if (facing < FACING) {
            ClientGameTestPlayerActions.turnTowards(this.context, target, ticks);
        }
    }

    private void useRobot() {
        final int id = this.robotId();
        this.turnTowards(this.robotFace(id), TURN_TICKS / 2);
        ClientGameTestPlayerActions.requireLookingAtEntity(this.context, id);
        ClientGameTestPlayerActions.click(this.context, options -> options.keyUse);
        this.context.waitTicks(2);
    }

    private int robotId() {
        return this.server.computeOnServer(server -> this.robot(player(server)).getId());
    }

    private Vec3 robotFace(final int id) {
        return this.context.computeOnClient(
                client -> this.face(client.level.getEntity(id).position()));
    }

    /** Turns to {@code spot} like a person, then walks there. */
    private void walk(final Vec3 spot) {
        final double eyeHeight =
                this.context.computeOnClient(client -> (double) client.player.getEyeHeight());
        this.turnTowards(spot.add(0.0D, eyeHeight, 0.0D), TURN_TICKS);
        ClientGameTestPlayerActions.walkTo(this.context, spot, WALK_STOP_DISTANCE);
    }

    private void assertMode(final EnumRobotMode mode) {
        this.onPlayer(
                player ->
                        check(
                                this.robot(player).getMode() == mode,
                                "Expected " + mode + ", found " + this.robot(player).getMode()));
    }

    /** One scene: puts everything in place off camera, then films {@code play} as one stage. */
    private void scene(
            final String name,
            final String title,
            final String subtitle,
            final Consumer<ServerPlayer> setup,
            final Runnable play) {
        this.onPlayer(setup);
        this.context.waitTicks(SCENE_SETTLE_TICKS);
        ClientGameTestWaits.waitForWholeView(this.context, RENDER_IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        ClientGameTestCommands.clearChat(this.context);

        final String id = "robobuddy." + name;
        ClientGameTestStages.markStage(id);
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        play.run();
        ClientGameTestStages.endStage(this.context, id);
        if (this.keyboardHidden) {
            this.context.waitTicks(MESSAGE_SHOWN_TICKS);
            this.context.runOnClient(client -> InputOverlay.setEnabled(true));
            this.keyboardHidden = false;
        }
    }

    /** Until the scene ends, for a message above the hotbar that is as wide as the keyboard. */
    private void hideKeyboard() {
        this.context.waitTicks(CLICK_SHOWN_TICKS);
        this.context.runOnClient(client -> InputOverlay.setEnabled(false));
        this.keyboardHidden = true;
    }

    private List<ItemEntity> cores(final ServerPlayer player) {
        return player.level()
                .getEntitiesOfClass(
                        ItemEntity.class,
                        this.yard,
                        item -> item.getItem().is(ModItems.DAMAGED_ROBOT_CORE));
    }

    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    private void onPlayer(final Consumer<ServerPlayer> action) {
        this.server.runOnServer(minecraftServer -> action.accept(player(minecraftServer)));
    }

    private void awaitServer(
            final Predicate<ServerPlayer> condition, final int timeoutTicks, final String what) {
        // The companion may stand still at a chest for a moment.
        ClientGameTestStages.hold(
                () ->
                        ClientGameTestWaits.waitForServer(
                                this.context,
                                this.server,
                                minecraftServer -> condition.test(player(minecraftServer)),
                                timeoutTicks,
                                what));
    }

    /** Replaces every companion in the yard with one. */
    private RobotEntity spawn(
            final ServerPlayer player,
            final Vec3 position,
            final EnumRobotMode mode,
            final float yaw) {
        this.robots(player.level()).forEach(Entity::discard);
        return this.add(player, position, mode, yaw);
    }

    private RobotEntity add(
            final ServerPlayer player,
            final Vec3 position,
            final EnumRobotMode mode,
            final float yaw) {
        final RobotEntity robot =
                ModEntities.ROBOT.create(player.level(), EntitySpawnReason.COMMAND);
        robot.snapTo(position.x, position.y, position.z, yaw, 0.0F);
        robot.setYBodyRot(yaw);
        robot.setYHeadRot(yaw);
        robot.tame(player);
        robot.setMode(mode);
        player.level().addFreshEntity(robot);
        return robot;
    }

    private void addWithHealth(
            final ServerPlayer player, final double aside, final float share, final String label) {
        final Vec3 spot = this.at(3.3D, 13.5D + aside);
        final RobotEntity robot = this.add(player, spot, EnumRobotMode.FOLLOW, -WEST);
        robot.setNoAi(true); // it keeps facing the camera
        robot.setHealth(robot.getMaxHealth() * share);
        this.label(player, spot, label, Math.round(share * 100.0F) + " percent");
    }

    /** Two lines above a companion: a name in gold and what it means. */
    private void label(
            final ServerPlayer player, final Vec3 feet, final String name, final String meaning) {
        final MinecraftServer minecraftServer = player.level().getServer();
        minecraftServer
                .getCommands()
                .performPrefixedCommand(
                        minecraftServer.createCommandSourceStack().withSuppressedOutput(),
                        ("summon minecraft:text_display %s %s %s {billboard:\"center\","
                                        + "text:[{text:\"%s\",color:\"gold\",bold:true},"
                                        + "{text:\"\\n%s\",color:\"white\",bold:false}],"
                                        + "transformation:{translation:[0f,0f,0f],"
                                        + "scale:[0.5f,0.5f,0.5f],"
                                        + "left_rotation:[0f,0f,0f,1f],"
                                        + "right_rotation:[0f,0f,0f,1f]}}")
                                .formatted(feet.x, feet.y + LABEL_HEIGHT, feet.z, name, meaning));
    }

    private void husk(final ServerLevel level, final Vec3 position, final float health) {
        final Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.snapTo(position.x, position.y, position.z, SOUTH, 0.0F);
        husk.setHealth(health);
        level.addFreshEntity(husk);
    }

    private List<Husk> husks(final ServerLevel level) {
        return level.getEntitiesOfClass(Husk.class, this.yard);
    }

    private List<RobotEntity> robots(final ServerLevel level) {
        return level.getEntitiesOfClass(RobotEntity.class, this.yard);
    }

    private RobotEntity robot(final ServerPlayer player) {
        return this.robots(player.level()).getFirst();
    }

    private int count(final ServerPlayer player, final BlockPos chest, final Item item) {
        return ((Container) player.level().getBlockEntity(chest)).countItem(item);
    }

    private boolean isRipe(final ServerPlayer player, final BlockPos crop) {
        final BlockState state = player.level().getBlockState(crop);
        return state.getBlock() instanceof CropBlock block && block.isMaxAge(state);
    }

    private void hold(final ServerPlayer player, final ItemStack stack) {
        player.getInventory().clearContent();
        player.getInventory().setItem(0, stack);
    }

    private void layOut(final ServerLevel level, final ItemStack... stacks) {
        for (int index = 0; index < stacks.length; index++) {
            final Vec3 spot = this.at(FIRST_INGREDIENT_X + index * INGREDIENT_SPACING, TABLE_Z);
            final ItemEntity item =
                    new ItemEntity(level, spot.x, spot.y, spot.z, stacks[index], 0.0D, 0.0D, 0.0D);
            item.setNoPickUpDelay();
            level.addFreshEntity(item);
        }
    }

    /** Fills the main inventory from its first slot, and leaves the hotbar empty. */
    private void stock(final ServerPlayer player, final ItemStack... stacks) {
        player.getInventory().clearContent();
        for (int slot = 0; slot < stacks.length; slot++) {
            player.getInventory().setItem(FIRST_INVENTORY_SLOT + slot, stacks[slot]);
        }
    }

    private Vec3 at(final double x, final double z) {
        return new Vec3(x, this.floor, z);
    }

    private Vec3 face(final Vec3 feet) {
        return feet.add(0.0D, ROBOT_FACE_HEIGHT, 0.0D);
    }

    /** South of a new companion in Stay, so that one click puts it to work. */
    private void placeBehindRobot(final ServerPlayer player, final Vec3 spot) {
        this.hold(player, ItemStack.EMPTY);
        this.place(player, spot.add(0.0D, 0.0D, 2.6D), this.face(spot));
        this.spawn(player, spot, EnumRobotMode.STAY, SOUTH);
    }

    private void holdHusks(final ServerPlayer player, final boolean still) {
        this.husks(player.level()).forEach(husk -> husk.setNoAi(still));
    }

    /** Face to face with a companion at 3.3, 13.5. */
    private void placeAtRobot(final ServerPlayer player) {
        this.place(player, this.at(5.5D, 13.5D), this.face(this.at(3.3D, 13.5D)));
    }

    /**
     * Puts the player somewhere off camera, unhurt, already looking at {@code target} and without
     * anything lying around.
     */
    private void place(final ServerPlayer player, final Vec3 position, final Vec3 target) {
        final ServerLevel level = player.level();
        level.getEntitiesOfClass(ItemEntity.class, this.yard).forEach(Entity::discard);
        level.getEntitiesOfClass(Display.TextDisplay.class, this.yard).forEach(Entity::discard);
        this.husks(level).forEach(Entity::discard);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        final Vec3 view = target.subtract(position.add(0.0D, player.getEyeHeight(), 0.0D));
        final float yaw = (float) Math.toDegrees(Mth.atan2(-view.x, view.z));
        final float pitch = (float) Math.toDegrees(-Mth.atan2(view.y, view.horizontalDistance()));
        player.teleportTo(level, position.x, position.y, position.z, Set.of(), yaw, pitch, true);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void check(final boolean condition, final String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
