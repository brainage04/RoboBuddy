package io.github.brainage04.robobuddy;

import io.github.brainage04.robobuddy.client.RoboBuddyClient;
import io.github.brainage04.robobuddy.registry.ModBlocks;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotAssembly;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Boots a client on a real vanilla-terrain world, builds a small stage and photographs the
 * companion: every face, the idle and action poses, the sleeping pose, sorting and assembly. The
 * pictures go to {@code ROBOBUDDY_SHOTS_DIR} (default {@code shots}).
 */
@SuppressWarnings("UnstableApiUsage")
public class RoboBuddyClientGameTest implements FabricClientGameTest {
    private static final String SEED = "-1844727049180781334";
    private static final int STAGE_RADIUS = 12;
    private static final int CLEAR_HEIGHT = 10;
    private static final int SETTLE_TICKS = 40;
    private static final int POSE_TICKS = 10;
    private static final int SHOT_SIZE = 1024;
    private static final int WIDE_WIDTH = 1920;
    private static final int WIDE_HEIGHT = 1080;
    private static final int CLOSE_FOV = 38;
    private static final int WIDE_FOV = 70;
    private static final double CLOSE_DISTANCE = 3.6;
    private static final double DEFAULT_PITCH = 6.0;
    private static final double SLEEP_PITCH = 35.0;
    private static final double EYE_HEIGHT = 1.62;
    private static final double CAMERA_HEIGHT = 0.95;
    private static final double TARGET_HEIGHT = 0.75;
    private static final int SLEEP_WAIT_TICKS = 230;
    private static final int FOREVER_TICKS = 1_000_000;
    private static final int GAME_TIME_DAY = 6000;
    private static final int LOW_HEALTH = 5;
    private static final int SORT_WAIT_TICKS = 600;
    private static final double CENTER_OFFSET = 0.5;

    private BlockPos stage = BlockPos.ZERO;

    private static Path shotsDir() {
        final String dir = System.getenv("ROBOBUDDY_SHOTS_DIR");
        return Path.of(dir == null || dir.isEmpty() ? "shots" : dir);
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        context.runOnClient(
                client -> {
                    if (!RoboBuddyClient.isInitialized()) {
                        throw new AssertionError("The client initializer must run first");
                    }
                    if (!client.gui.hud.isHidden()) {
                        client.gui.hud.toggle();
                    }
                    client.options.gamma().set(1.0);
                    client.options.particles().set(ParticleStatus.ALL);
                    client.options.renderDistance().set(8);
                });
        try (TestSingleplayerContext world =
                context.worldBuilder()
                        .setUseConsistentSettings(false)
                        .adjustSettings(ui -> ui.setSeed(SEED))
                        .create()) {
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("gamerule spawn_mobs false");
            world.getServer().runCommand("weather clear");
            world.getServer().runCommand("time set " + GAME_TIME_DAY);
            world.getServer().runCommand("time pause");
            this.buildStage(context, world);
            this.faceGallery(context, world);
            this.poses(context, world);
            this.workShots(context, world);
        }
    }

    // ---- stage
    // -----------------------------------------------------------------------------------------------

    private void buildStage(
            final ClientGameTestContext context, final TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a 0 200 0");
        context.waitTicks(SETTLE_TICKS);
        final int ground =
                world.getServer()
                        .computeOnServer(
                                server ->
                                        server.overworld()
                                                .getHeight(
                                                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                                        0,
                                                        0));
        this.stage = new BlockPos(0, ground, 0);
        world.getServer()
                .runCommand(
                        String.format(
                                "fill %d %d %d %d %d %d minecraft:air",
                                -STAGE_RADIUS,
                                ground,
                                -STAGE_RADIUS,
                                STAGE_RADIUS,
                                ground + CLEAR_HEIGHT,
                                STAGE_RADIUS));
        world.getServer()
                .runCommand(
                        String.format(
                                "fill %d %d %d %d %d %d minecraft:polished_andesite",
                                -STAGE_RADIUS,
                                ground - 1,
                                -STAGE_RADIUS,
                                STAGE_RADIUS,
                                ground - 1,
                                STAGE_RADIUS));
        context.waitTicks(SETTLE_TICKS);
    }

    private void camera(
            final TestSingleplayerContext world,
            final double x,
            final double z,
            final double distance,
            final int fov,
            final ClientGameTestContext context) {
        this.camera(world, x, z, distance, fov, DEFAULT_PITCH, context);
    }

    private void camera(
            final TestSingleplayerContext world,
            final double x,
            final double z,
            final double distance,
            final int fov,
            final double pitch,
            final ClientGameTestContext context) {
        context.runOnClient(client -> client.options.fov().set(fov));
        final double ground = this.stage.getY();
        world.getServer()
                .runCommand(
                        String.format(
                                Locale.ROOT,
                                "tp @a %.3f %.3f %.3f 180 %.1f",
                                x,
                                ground + CAMERA_HEIGHT - EYE_HEIGHT + TARGET_HEIGHT,
                                z + distance,
                                pitch));
    }

    private void shot(
            final ClientGameTestContext context,
            final String name,
            final int width,
            final int height) {
        context.takeScreenshot(
                TestScreenshotOptions.of(name)
                        .disableCounterPrefix()
                        .withDestinationDir(shotsDir())
                        .withSize(width, height));
    }

    private RobotEntity summon(
            final TestSingleplayerContext world,
            final double x,
            final double z,
            final EnumRobotMode mode) {
        return this.summon(world, x, z, mode, true);
    }

    private RobotEntity summon(
            final TestSingleplayerContext world,
            final double x,
            final double z,
            final EnumRobotMode mode,
            final boolean frozen) {
        return world.getServer()
                .computeOnServer(
                        server -> {
                            final ServerLevel level = server.overworld();
                            final RobotEntity robot =
                                    ModEntities.ROBOT.create(level, EntitySpawnReason.COMMAND);
                            robot.snapTo(x + CENTER_OFFSET, this.stage.getY(), z + CENTER_OFFSET, 0.0F, 0.0F);
                            robot.setNoAi(frozen);
                            robot.setTame(true, false);
                            robot.setMode(mode);
                            level.addFreshEntity(robot);
                            return robot;
                        });
    }

    private void clearRobots(final TestSingleplayerContext world) {
        world.getServer()
                .runOnServer(
                        server -> {
                            final List<Entity> doomed = new ArrayList<>();
                            for (final Entity entity : server.overworld().getAllEntities()) {
                                if (entity instanceof RobotEntity || entity instanceof ItemEntity) {
                                    doomed.add(entity);
                                }
                            }
                            doomed.forEach(Entity::discard);
                        });
    }

    // ---- shots
    // -----------------------------------------------------------------------------------------------

    private void faceGallery(
            final ClientGameTestContext context, final TestSingleplayerContext world) {
        final EnumRobotEmotion[] faces = EnumRobotEmotion.values();
        final List<RobotEntity> robots = new ArrayList<>();
        final double spacing = 1.2;
        for (int i = 0; i < faces.length; i++) {
            final RobotEntity robot =
                    this.summon(
                            world,
                            (i - (faces.length - 1) / 2.0) * spacing,
                            0.0,
                            EnumRobotMode.FOLLOW);
            robots.add(robot);
            final EnumRobotEmotion face = faces[i];
            world.getServer().runOnServer(server -> robot.express(face, FOREVER_TICKS));
        }
        this.camera(world, 0.0, 0.0, 7.0, WIDE_FOV, context);
        context.waitTicks(SETTLE_TICKS);
        this.shot(context, "00_all_emotions", WIDE_WIDTH, WIDE_HEIGHT);
        this.clearRobots(world);
        for (final EnumRobotEmotion face : faces) {
            final RobotEntity robot = this.summon(world, 0.0, 0.0, EnumRobotMode.FOLLOW);
            world.getServer()
                    .runOnServer(
                            server -> {
                                robot.express(face, FOREVER_TICKS);
                                if (face == EnumRobotEmotion.WORRIED_LOW_HP) {
                                    robot.setHealth(LOW_HEALTH);
                                }
                            });
            this.camera(world, 0.0, 0.0, CLOSE_DISTANCE, CLOSE_FOV, context);
            context.waitTicks(SETTLE_TICKS);
            this.shot(context, "face_" + face.texturePart(), SHOT_SIZE, SHOT_SIZE);
            this.clearRobots(world);
        }
    }

    private void poses(final ClientGameTestContext context, final TestSingleplayerContext world) {
        // waving when the owner returns
        final RobotEntity robot = this.summon(world, 0.0, 0.0, EnumRobotMode.FOLLOW);
        world.getServer()
                .runOnServer(
                        server -> {
                            robot.triggerAction(EnumRobotAction.WAVE);
                            robot.express(EnumRobotEmotion.HAPPY, FOREVER_TICKS);
                        });
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE, CLOSE_FOV, context);
        context.waitTicks(POSE_TICKS);
        this.shot(context, "pose_happy_wave", SHOT_SIZE, SHOT_SIZE);
        this.clearRobots(world);

        // carrying items with both arms out, focused
        final RobotEntity carrier = this.summon(world, 0.0, 0.0, EnumRobotMode.WORK);
        world.getServer()
                .runOnServer(
                        server -> {
                            carrier.getInventory().addItem(new ItemStack(Items.OAK_PLANKS, 32));
                            carrier.getInventory().addItem(new ItemStack(Items.COBBLESTONE, 16));
                            carrier.express(EnumRobotEmotion.FOCUSED_WORKING, FOREVER_TICKS);
                        });
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE, CLOSE_FOV, context);
        context.waitTicks(SETTLE_TICKS);
        this.shot(context, "pose_carrying_items", SHOT_SIZE, SHOT_SIZE);
        this.clearRobots(world);

        // an attack lunge in combat
        final RobotEntity fighter = this.summon(world, 0.0, 0.0, EnumRobotMode.FOLLOW);
        world.getServer()
                .runOnServer(
                        server -> {
                            fighter.express(EnumRobotEmotion.COMBAT_ALERT, FOREVER_TICKS);
                            fighter.swingForAttack(InteractionHand.MAIN_HAND);
                        });
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE, CLOSE_FOV, context);
        context.waitTicks(2);
        this.shot(context, "pose_attack_lunge", SHOT_SIZE, SHOT_SIZE);
        this.clearRobots(world);

        // absorbing an ore
        final RobotEntity eater = this.summon(world, 0.0, 0.0, EnumRobotMode.FOLLOW);
        world.getServer()
                .runOnServer(
                        server -> {
                            eater.triggerAction(EnumRobotAction.ABSORB);
                            eater.express(EnumRobotEmotion.EATING_ORE, FOREVER_TICKS);
                        });
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE, CLOSE_FOV, context);
        context.waitTicks(POSE_TICKS);
        this.shot(context, "pose_absorbing_ore", SHOT_SIZE, SHOT_SIZE);
        this.clearRobots(world);

        // staying: sitting first, then powered down on its back with floating Z
        final RobotEntity sitter = this.summon(world, 0.0, 0.0, EnumRobotMode.STAY);
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE, CLOSE_FOV, context);
        context.waitTicks(SETTLE_TICKS);
        this.shot(context, "pose_stay_sitting", SHOT_SIZE, SHOT_SIZE);
        context.waitTicks(SLEEP_WAIT_TICKS);
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE - 0.6, CLOSE_FOV, SLEEP_PITCH, context);
        context.waitTicks(POSE_TICKS);
        this.shot(context, "pose_sleeping_on_back", SHOT_SIZE, SHOT_SIZE);
        world.getServer().runOnServer(server -> sitter.discard());
        this.clearRobots(world);

        // the Robot Core assembling on a chassis
        final BlockPos chassis = this.stage.offset(0, 0, 0);
        world.getServer()
                .runOnServer(
                        server -> {
                            final ServerLevel level = server.overworld();
                            level.setBlock(chassis, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                            level.setBlock(
                                    chassis.above(),
                                    ModBlocks.ROBOT_CORE
                                            .defaultBlockState()
                                            .setValue(
                                                    net.minecraft.world.level.block
                                                            .HorizontalDirectionalBlock.FACING,
                                                    Direction.SOUTH),
                                    3);
                        });
        this.camera(world, 0.0, 0.0, CLOSE_DISTANCE + 1.0, CLOSE_FOV, context);
        context.waitTicks(POSE_TICKS);
        this.shot(context, "assembly_core_on_chassis", SHOT_SIZE, SHOT_SIZE);
        world.getServer()
                .runOnServer(
                        server -> {
                            final ServerLevel level = server.overworld();
                            RobotAssembly.assemble(
                                    level,
                                    chassis,
                                    Direction.SOUTH,
                                    null,
                                    new ItemStack(ModItems.ROBOT_CORE));
                        });
        context.waitTicks(POSE_TICKS);
        this.shot(context, "assembly_robot_appears", SHOT_SIZE, SHOT_SIZE);
        this.clearRobots(world);
    }

    private void workShots(
            final ClientGameTestContext context, final TestSingleplayerContext world) {
        // a copper input chest, two sorted chests and a companion carrying between them
        final int ground = this.stage.getY();
        world.getServer()
                .runOnServer(
                        server -> {
                            final ServerLevel level = server.overworld();
                            this.placeChest(
                                    level,
                                    new BlockPos(-4, ground, -2),
                                    Blocks.COPPER_CHEST
                                            .weathering()
                                            .unaffected()
                                            .defaultBlockState(),
                                    new ItemStack(Items.OAK_PLANKS, 40),
                                    new ItemStack(Items.COBBLESTONE, 64),
                                    new ItemStack(Items.BIRCH_PLANKS, 10));
                            this.placeChest(
                                    level,
                                    new BlockPos(4, ground, -2),
                                    Blocks.CHEST.defaultBlockState(),
                                    new ItemStack(Items.OAK_PLANKS));
                            this.placeChest(
                                    level,
                                    new BlockPos(4, ground, 2),
                                    Blocks.CHEST.defaultBlockState(),
                                    new ItemStack(Items.COBBLESTONE));
                        });
        final RobotEntity robot = this.summon(world, 0.0, 0.0, EnumRobotMode.WORK, false);
        this.camera(world, 0.0, -3.0, 9.0, WIDE_FOV, context);
        for (int tick = 0; tick < SORT_WAIT_TICKS; tick++) {
            final boolean carrying =
                    world.getServer().computeOnServer(server -> !robot.getMainHandItem().isEmpty());
            if (carrying) {
                break;
            }
            context.waitTick();
        }
        System.out.println(
                "robobuddy work state: "
                        + world.getServer()
                                .computeOnServer(
                                        server ->
                                                "pos "
                                                        + robot.blockPosition()
                                                        + " mode "
                                                        + robot.getMode()
                                                        + " pouch "
                                                        + robot.getInventory()
                                                        + " home "
                                                        + robot.getHomePos()
                                                        + " noAi "
                                                        + robot.isNoAi()
                                                        + " effectiveAi "
                                                        + robot.isEffectiveAi()
                                                        + " alive "
                                                        + robot.isAlive()
                                                        + " ticks "
                                                        + robot.tickCount
                                                        + " ticking "
                                                        + server.overworld()
                                                                .isPositionEntityTicking(
                                                                        robot.blockPosition())
                                                        + " chests "
                                                        + io.github.brainage04.robobuddy.robot.work
                                                                .ContainerScanner.scan(
                                                                        server.overworld(),
                                                                        robot.blockPosition(),
                                                                        12,
                                                                        5)
                                                                .size()));
        this.shot(context, "work_carrying_between_chests", WIDE_WIDTH, WIDE_HEIGHT);
        context.waitTicks(SORT_WAIT_TICKS);
        this.shot(context, "work_sorted", WIDE_WIDTH, WIDE_HEIGHT);
        this.clearRobots(world);
    }

    private void placeChest(
            final ServerLevel level,
            final BlockPos pos,
            final net.minecraft.world.level.block.state.BlockState state,
            final ItemStack... items) {
        level.setBlock(pos, state, 3);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            for (int slot = 0; slot < items.length; slot++) {
                chest.setItem(slot, items[slot]);
            }
        }
    }
}
