package io.github.brainage04.robobuddy;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCrafting;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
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
import net.minecraft.world.phys.Vec2;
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
    private static final int ACTION_TIMEOUT_TICKS = 100;
    private static final int WORK_TIMEOUT_TICKS = 900;
    private static final int FIGHT_TIMEOUT_TICKS = 400;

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
    private static final int INGOTS = 3;
    private static final int SORTED_ITEMS = 16;
    private static final double ROBOT_FACE_HEIGHT = 0.9D;
    private static final double FACE_SPACING = 1.3D;
    private static final double WALK_STOP_DISTANCE = 0.4D;
    private static final double NEAR_SLEEPER = 2.2D;
    private static final double FOLLOW_DISTANCE = 10.0D;
    private static final double LAST_FACE_X = 11.4D;

    /** The second tab of the advancement screen, in GUI pixels at the film's size. */
    private static final Vec2 ROBOBUDDY_TAB = new Vec2(240.0F, 99.0F);

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final int floor;
    private final BlockPos input;
    private final BlockPos planksChest;
    private final BlockPos stoneChest;
    private final BlockPos button;
    private final BlockPos lamp;
    private final BlockPos table;
    private final BlockPos chassis;
    private final BlockPos dispenser;
    private final AABB yard;
    private RobotEntity sleeper;

    private RoboBuddyShowcase(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final int floor) {
        this.context = context;
        this.server = server;
        this.floor = floor;
        this.input = new BlockPos(4, floor, 3);
        this.planksChest = new BlockPos(7, floor, 3);
        this.stoneChest = new BlockPos(9, floor, 3);
        this.button = new BlockPos(10, floor, 3);
        this.lamp = new BlockPos(11, floor, 3);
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
        level.setBlockAndUpdate(this.lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        for (int x = 2; x <= 13; x++) {
            final BlockPos fence = new BlockPos(x, this.floor, 0);
            level.setBlockAndUpdate(fence, Blocks.SPRUCE_LEAVES.defaultBlockState());
        }
        this.resetWork(level);
    }

    /** Mixed items in the copper chest, one matching item in each chest, and three ripe crops. */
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
        level.setBlockAndUpdate(
                this.button,
                Blocks.STONE_BUTTON
                        .defaultBlockState()
                        .setValue(ButtonBlock.FACE, AttachFace.WALL)
                        .setValue(ButtonBlock.FACING, Direction.WEST));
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
                "Mixed items wait in the copper chest, and the ripe wheat waits for you",
                player -> this.place(player, this.at(6.0D, 10.0D), NORTH),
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
                    this.walk(this.at(4.8D, 6.0D));
                    ClientGameTestPlayerActions.turnTowards(
                            this.context, Vec3.atCenterOf(this.input), TURN_TICKS);
                    ClientGameTestPlayerActions.useOnBlock(this.context, this.input);
                    this.context.waitForScreen(AbstractContainerScreen.class);
                    this.rest(READ_TICKS);
                    this.context.getInput().pressKey(options -> options.keyInventory);
                    this.context.waitFor(client -> client.gui.screen() == null);
                });
    }

    private void filmBuilding() {
        this.scene(
                "craft",
                "Craft a Robot Core",
                "Amethyst, redstone, iron, diamond, copper and glowstone",
                player -> {
                    player.getInventory().clearContent();
                    this.place(player, this.at(FIRST_INGREDIENT_X - 1.6D, TABLE_Z), -WEST);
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
                player -> {
                    this.hold(player, new ItemStack(ModItems.ROBOT_CORE));
                    this.place(player, this.at(10.6D, 11.5D), -WEST);
                },
                this::assemble);
    }

    private void filmModes() {
        this.scene(
                "stay",
                "Stay",
                "Click it with an empty hand and it waits where it is",
                player -> {
                    this.place(player, this.at(5.5D, 13.5D), WEST);
                    this.spawn(player, this.at(3.3D, 13.5D), EnumRobotMode.FOLLOW, -WEST)
                            .setNoAi(true); // it keeps facing the camera
                },
                () -> {
                    this.useRobot();
                    this.assertMode(EnumRobotMode.STAY);
                });
        this.scene(
                "sleep",
                "Asleep",
                "Left alone in Stay it falls asleep, and it wakes when you come close",
                player -> this.place(player, SLEEPER_VIEW.add(0.0D, this.floor, 0.0D), SOUTH),
                () -> {
                    this.onPlayer(
                            player -> check(this.sleeper.isRobotSleeping(), "It must be asleep"));
                    final Vec3 face = this.robotFace(this.sleeper.getId());
                    ClientGameTestPlayerActions.turnTowards(this.context, face, TURN_TICKS);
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
                    this.place(player, this.at(10.0D, 13.5D), -WEST);
                    this.sleeper.discard();
                    // It waits for the scene to start.
                    this.spawn(player, this.at(12.0D, 13.5D), EnumRobotMode.FOLLOW, WEST)
                            .setNoAi(true);
                },
                () -> {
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
                "It sorts the copper chest, presses the button and replants the wheat",
                player -> {
                    this.resetWork(player.level());
                    this.place(player, this.at(6.5D, 10.0D), NORTH);
                    this.spawn(player, this.at(6.5D, 7.7D), EnumRobotMode.STAY, SOUTH);
                },
                () -> {
                    this.useRobot();
                    this.assertMode(EnumRobotMode.WORK);
                    // The button springs back, so a press is remembered.
                    final AtomicBoolean pressed = new AtomicBoolean();
                    this.awaitServer(
                            player -> {
                                if (player.level()
                                        .getBlockState(this.button)
                                        .getValue(ButtonBlock.POWERED)) {
                                    pressed.set(true);
                                }
                                return pressed.get()
                                        && this.count(player, this.planksChest, Items.OAK_PLANKS)
                                                > SORTED_ITEMS
                                        && this.count(player, this.stoneChest, Items.COBBLESTONE)
                                                > SORTED_ITEMS
                                        && this.crops().stream()
                                                .noneMatch(crop -> this.isRipe(player, crop));
                            },
                            WORK_TIMEOUT_TICKS,
                            "the companion sorts, presses the button and harvests the wheat");
                    this.lookAtResult("the replanted wheat", Vec3.atCenterOf(this.crops().get(1)));
                });
        this.scene(
                "sorted",
                "All sorted",
                "The planks are with the planks, and the stone with the stone",
                player -> {
                    this.place(player, this.at(7.5D, 6.0D), NORTH);
                },
                () -> {
                    this.onPlayer(
                            player ->
                                    check(
                                            this.count(player, this.planksChest, Items.OAK_PLANKS)
                                                            == SORTED_ITEMS + 1
                                                    && this.count(
                                                                    player,
                                                                    this.stoneChest,
                                                                    Items.COBBLESTONE)
                                                            == SORTED_ITEMS + 1,
                                            "Each chest must hold all items of its kind"));
                    ClientGameTestPlayerActions.turnTowards(
                            this.context, Vec3.atCenterOf(this.planksChest), TURN_TICKS);
                    ClientGameTestPlayerActions.useOnBlock(this.context, this.planksChest);
                    this.context.waitForScreen(AbstractContainerScreen.class);
                    this.rest(READ_TICKS);
                    this.context.getInput().pressKey(options -> options.keyInventory);
                    this.context.waitFor(client -> client.gui.screen() == null);
                });
    }

    private void filmFights() {
        this.scene(
                "guard",
                "Guard",
                "In Work it also fights monsters that come into its area",
                player -> {
                    this.place(player, this.at(6.5D, 15.5D), NORTH);
                    this.spawn(player, this.at(6.5D, 11.5D), EnumRobotMode.WORK, NORTH);
                    this.husk(player.level(), this.at(9.5D, 7.5D), 15.0F);
                },
                () -> {
                    ClientGameTestPlayerActions.turnTowards(
                            this.context, this.face(this.at(9.5D, 7.5D)), TURN_TICKS);
                    this.awaitServer(
                            player -> this.husks(player.level()).isEmpty(),
                            FIGHT_TIMEOUT_TICKS,
                            "the companion defeats the husk");
                    this.lookAtResult("the companion that won", this.robotFace(this.robotId()));
                });
        this.scene(
                "heal",
                "Heal it with metal",
                "At low health it looks worried, and every ingot or gem helps",
                player -> {
                    this.hold(player, new ItemStack(Items.IRON_INGOT, INGOTS));
                    this.place(player, this.at(5.5D, 13.5D), WEST);
                    final RobotEntity robot =
                            this.spawn(player, this.at(3.3D, 13.5D), EnumRobotMode.STAY, -WEST);
                    robot.setNoAi(true); // it keeps facing the camera
                    robot.setHealth(LOW_HEALTH);
                },
                () -> {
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
                    this.place(player, this.at(5.5D, 13.5D), WEST);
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
                    this.place(player, this.at(6.5D, 15.0D), NORTH);
                    this.spawn(player, this.at(6.5D, 11.0D), EnumRobotMode.WORK, NORTH)
                            .setHealth(1.0F);
                    this.husk(player.level(), this.at(6.5D, 5.0D), 20.0F);
                    // They wait for the scene to start.
                    this.robot(player).setNoAi(true);
                    this.husks(player.level()).forEach(husk -> husk.setNoAi(true));
                },
                () -> {
                    this.onPlayer(
                            player -> {
                                this.robot(player).setNoAi(false);
                                this.husks(player.level()).forEach(husk -> husk.setNoAi(false));
                            });
                    ClientGameTestPlayerActions.turnTowards(
                            this.context, this.robotFace(this.robotId()), TURN_TICKS);
                    this.awaitServer(
                            player -> !this.cores(player).isEmpty(),
                            FIGHT_TIMEOUT_TICKS,
                            "the companion drops its core");
                    this.onPlayer(player -> this.husks(player.level()).forEach(Entity::discard));
                    this.lookAtResult(
                            "the core on the ground",
                            this.server.computeOnServer(
                                    minecraftServer ->
                                            this.cores(player(minecraftServer))
                                                    .getFirst()
                                                    .position()));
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
                    this.place(player, this.at(11.0D, 9.9D), -WEST);
                    player.level()
                            .setBlockAndUpdate(
                                    this.chassis,
                                    Blocks.COPPER_BLOCK
                                            .weathering()
                                            .unaffected()
                                            .defaultBlockState());
                },
                () ->
                        this.craft(
                                List.of(List.of(1), List.of(2, 3)),
                                FIRST_INVENTORY_MENU_SLOT,
                                ModItems.ROBOT_CORE));
        this.scene(
                "rebuild",
                "Back again",
                "Place the core again, this time on a copper block",
                player -> {
                    this.hold(player, new ItemStack(ModItems.ROBOT_CORE));
                    this.place(player, this.at(10.6D, 11.5D), -WEST);
                },
                this::assemble);
    }

    private void filmFaces() {
        this.scene(
                "dispenser",
                "Built by a dispenser",
                "Nobody owns this one until you click it with an empty hand",
                player -> {
                    this.hold(player, ItemStack.EMPTY);
                    this.place(player, this.at(6.0D, 13.5D), WEST);
                    this.robots(player.level()).forEach(Entity::discard);
                    this.buildDispenser(player.level());
                },
                () -> {
                    ClientGameTestPlayerActions.turnTowards(
                            this.context,
                            Vec3.atBottomCenterOf(this.dispenser.above()).add(0.0D, 0.06D, 0.0D),
                            TURN_TICKS);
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
                    this.place(player, this.at(1.3D, 13.0D), NORTH);
                    this.robots(player.level()).forEach(Entity::discard);
                    final BlockState air = Blocks.AIR.defaultBlockState();
                    player.level().setBlockAndUpdate(this.dispenser.above(), air);
                    player.level().setBlockAndUpdate(this.dispenser, air);
                    final EnumRobotEmotion[] faces = EnumRobotEmotion.values();
                    for (int face = 0; face < faces.length; face++) {
                        final double x = 6.5D + (face - (faces.length - 1) / 2.0D) * FACE_SPACING;
                        final RobotEntity robot =
                                this.add(player, this.at(x, 10.5D), EnumRobotMode.FOLLOW, SOUTH);
                        robot.setNoAi(true);
                        robot.express(faces[face], FOREVER_TICKS);
                    }
                },
                () -> {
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
                    this.context.getInput().holdKey(options -> options.keyRight);
                    this.context.waitFor(
                            client -> client.player.getX() > LAST_FACE_X, ACTION_TIMEOUT_TICKS);
                    this.context.getInput().releaseKey(options -> options.keyRight);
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
                    this.context.getInput().pressKey(options -> options.keyAdvancements);
                    this.context.waitForScreen(AdvancementsScreen.class);
                    ClientGameTestMouse.click(
                            this.context, ROBOBUDDY_TAB, InputConstants.MOUSE_BUTTON_LEFT);
                    this.rest(READ_TICKS * 2);
                    this.context.getInput().pressKey(options -> options.keyAdvancements);
                    this.context.waitFor(client -> client.gui.screen() == null);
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
        ClientGameTestPlayerActions.turnTowards(
                this.context, Vec3.atCenterOf(this.table).add(0.0D, 0.4D, 0.0D), TURN_TICKS);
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

    private void assemble() {
        ClientGameTestPlayerActions.turnTowards(
                this.context, Vec3.atCenterOf(this.chassis).add(0.0D, 0.3D, 0.0D), TURN_TICKS);
        ClientGameTestPlayerActions.useOnBlock(this.context, this.chassis);
        this.awaitServer(
                player -> !this.robots(player.level()).isEmpty(),
                ACTION_TIMEOUT_TICKS,
                "the core and the block become a companion");
    }

    private void useRobot() {
        final int id = this.robotId();
        ClientGameTestPlayerActions.turnTowards(this.context, this.robotFace(id), TURN_TICKS / 2);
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
        ClientGameTestPlayerActions.turnTowards(
                this.context, spot.add(0.0D, eyeHeight, 0.0D), TURN_TICKS);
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

        final String id = "robobuddy." + name;
        ClientGameTestStages.markStage(id);
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        play.run();
        ClientGameTestStages.endStage(this.context, id);
    }

    private List<ItemEntity> cores(final ServerPlayer player) {
        return player.level()
                .getEntitiesOfClass(
                        ItemEntity.class,
                        this.yard,
                        item -> item.getItem().is(ModItems.DAMAGED_ROBOT_CORE));
    }

    private void lookAtResult(final String shown, final Vec3 target) {
        ClientGameTestStages.allowClosingTurn(
                this.context,
                shown,
                "The companion acts on its own, so nothing else ends the scene");
        ClientGameTestPlayerActions.turnTowards(this.context, target, TURN_TICKS);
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

    /** Puts the player somewhere off camera, unhurt and without anything lying around. */
    private void place(final ServerPlayer player, final Vec3 position, final float yaw) {
        final ServerLevel level = player.level();
        level.getEntitiesOfClass(ItemEntity.class, this.yard).forEach(Entity::discard);
        this.husks(level).forEach(Entity::discard);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.teleportTo(level, position.x, position.y, position.z, Set.of(), yaw, 15.0F, true);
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
