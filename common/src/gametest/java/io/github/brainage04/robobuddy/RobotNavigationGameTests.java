package io.github.brainage04.robobuddy;

import io.github.brainage04.robobuddy.gametest.ServerGameTest;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.navigation.RobotNavigation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** How a companion gets about, in a room split by a wall at x = 3 with one opening. */
public final class RobotNavigationGameTests {
    private static final int SIZE = 7;
    private static final double SPEED = 1.15;
    private static final int REPATH_TICKS = 10;
    private static final BlockPos OPENING = new BlockPos(3, 1, 3);
    private static final BlockPos WEST = new BlockPos(1, 1, 3);
    private static final BlockPos EAST = new BlockPos(6, 1, 3);

    private RobotNavigationGameTests() {}

    private static void room(final GameTestHelper helper, final Block opening) {
        for (int x = 0; x <= SIZE; x++) {
            for (int z = 0; z <= SIZE; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= 3; y++) {
                    helper.setBlock(
                            new BlockPos(x, y, z), x == OPENING.getX() ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
        final BlockState state =
                opening.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        helper.setBlock(OPENING, state);
        helper.setBlock(
                OPENING.above(),
                opening instanceof DoorBlock
                        ? state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
                        : Blocks.AIR.defaultBlockState());
    }

    /** A companion that does nothing but walk where it is sent. */
    private static RobotEntity walker(final GameTestHelper helper, final BlockPos pos) {
        final RobotEntity robot = helper.spawn(ModEntities.ROBOT, pos);
        robot.removeAllGoals(
                goal -> !(goal instanceof FloatGoal) && !(goal instanceof OpenDoorGoal));
        return robot;
    }

    /** Asks again and again, as goals do: the game plans no path for a mob in the air. */
    private static void send(
            final GameTestHelper helper, final RobotEntity robot, final BlockPos pos) {
        final BlockPos to = helper.absolutePos(pos);
        helper.onEachTick(
                () -> {
                    if (helper.getTick() % REPATH_TICKS == 0) {
                        robot.getNavigation()
                                .moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, SPEED);
                    }
                });
    }

    private static void assertNear(
            final GameTestHelper helper, final RobotEntity robot, final BlockPos pos) {
        final BlockPos at = robot.blockPosition();
        helper.assertTrue(
                at.distManhattan(helper.absolutePos(pos)) <= 1,
                "The companion is at " + at + ", not at " + helper.absolutePos(pos));
    }

    private static void assertOpen(final GameTestHelper helper, final boolean open) {
        helper.assertBlockProperty(OPENING, BlockStateProperties.OPEN, open);
    }

    @ServerGameTest(maxTicks = 200)
    public static void opensAndClosesADoorOnItsWay(final GameTestHelper helper) {
        room(helper, Blocks.OAK_DOOR);
        final RobotEntity robot = walker(helper, WEST);
        send(helper, robot, EAST);
        helper.startSequence()
                .thenWaitUntil(() -> assertOpen(helper, true))
                .thenWaitUntil(() -> assertNear(helper, robot, EAST))
                .thenWaitUntil(() -> assertOpen(helper, false))
                .thenSucceed();
    }

    private static RobotEntity journeyer(final GameTestHelper helper, final BlockPos pos) {
        final RobotEntity robot = walker(helper, pos);
        ((RobotNavigation) robot.getNavigation()).useJourney(true);
        return robot;
    }

    /** Sends a journeying companion through the opening and expects it shut behind. */
    private static void closesBehind(final GameTestHelper helper, final Block opening) {
        room(helper, opening);
        final RobotEntity robot = journeyer(helper, WEST);
        send(helper, robot, EAST);
        helper.startSequence()
                .thenWaitUntil(() -> assertOpen(helper, true))
                .thenWaitUntil(() -> assertOpen(helper, false))
                .thenExecute(
                        () ->
                                helper.assertTrue(
                                        !robot.getBoundingBox()
                                                        .intersects(
                                                                new AABB(
                                                                        helper.absolutePos(
                                                                                OPENING)))
                                                && robot.getX()
                                                        > helper.absolutePos(OPENING).getX(),
                                        "It is through before the opening shuts"))
                .thenWaitUntil(() -> assertNear(helper, robot, EAST))
                .thenExecuteAfter(REPATH_TICKS, () -> assertOpen(helper, false))
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 200)
    public static void journeyClosesADoorBehindIt(final GameTestHelper helper) {
        closesBehind(helper, Blocks.OAK_DOOR);
    }

    @ServerGameTest(maxTicks = 200)
    public static void journeyClosesAFenceGateBehindIt(final GameTestHelper helper) {
        closesBehind(helper, Blocks.OAK_FENCE_GATE);
    }

    @ServerGameTest(maxTicks = 200)
    public static void journeyLeavesAnOpenDoorOpen(final GameTestHelper helper) {
        room(helper, Blocks.OAK_DOOR);
        useDoor(helper, true);
        final RobotEntity robot = journeyer(helper, WEST);
        send(helper, robot, EAST);
        helper.onEachTick(() -> assertOpen(helper, true));
        helper.startSequence()
                .thenWaitUntil(() -> assertNear(helper, robot, EAST))
                .thenIdle(40)
                .thenSucceed();
    }

    private static void useDoor(final GameTestHelper helper, final boolean open) {
        final BlockPos pos = helper.absolutePos(OPENING);
        final BlockState state = helper.getLevel().getBlockState(pos);
        ((DoorBlock) state.getBlock()).setOpen(null, helper.getLevel(), state, pos, open);
    }

    @ServerGameTest(maxTicks = 300)
    public static void journeyHoldsTheDoorForOthers(final GameTestHelper helper) {
        room(helper, Blocks.OAK_DOOR);
        final RobotEntity robot = journeyer(helper, WEST);
        send(helper, robot, EAST);
        final Chicken[] chicken = new Chicken[1];
        helper.startSequence()
                .thenWaitUntil(() -> assertNear(helper, robot, OPENING))
                .thenWaitUntil(() -> assertOpen(helper, true))
                .thenExecute(
                        () -> {
                            chicken[0] = helper.spawnWithNoFreeWill(EntityTypes.CHICKEN, OPENING);
                            chicken[0].setNoAi(true);
                        })
                .thenWaitUntil(() -> assertNear(helper, robot, EAST))
                .thenExecuteFor(40, () -> assertOpen(helper, true))
                .thenExecute(() -> chicken[0].discard())
                .thenWaitUntil(() -> assertOpen(helper, false))
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 200)
    public static void journeyForgetsADoorSomebodyElseUsed(final GameTestHelper helper) {
        room(helper, Blocks.OAK_DOOR);
        final RobotEntity robot = journeyer(helper, WEST);
        send(helper, robot, EAST);
        helper.startSequence()
                .thenWaitUntil(() -> assertOpen(helper, true))
                .thenWaitUntil(
                        () ->
                                helper.assertTrue(
                                        robot.getBoundingBox()
                                                .intersects(new AABB(helper.absolutePos(OPENING))),
                                        "It is in the doorway"))
                .thenExecute(() -> useDoor(helper, false))
                .thenExecuteAfter(1, () -> useDoor(helper, true))
                .thenWaitUntil(() -> assertNear(helper, robot, EAST))
                .thenExecuteFor(40, () -> assertOpen(helper, true))
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 200)
    public static void removedRobotLeavesNoDoorOpen(final GameTestHelper helper) {
        room(helper, Blocks.OAK_DOOR);
        final RobotEntity robot = journeyer(helper, WEST);
        send(helper, robot, EAST);
        helper.startSequence()
                .thenWaitUntil(() -> assertOpen(helper, true))
                .thenExecute(robot::discard)
                .thenExecute(() -> assertOpen(helper, false))
                .thenSucceed();
    }

    @ServerGameTest(maxTicks = 600)
    public static void robotsPassOneDoorBothWays(final GameTestHelper helper) {
        room(helper, Blocks.OAK_DOOR);
        final List<Runnable> checks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final int lane = 1 + 2 * (i / 2) + (i / 2);
            final BlockPos west = new BlockPos(1, 1, lane);
            final BlockPos east = new BlockPos(6, 1, lane);
            final boolean eastward = i % 2 == 0;
            final RobotEntity robot = journeyer(helper, eastward ? west : east);
            send(helper, robot, eastward ? east : west);
            checks.add(() -> assertNear(helper, robot, eastward ? east : west));
        }
        helper.startSequence()
                .thenWaitUntil(() -> checks.forEach(Runnable::run))
                .thenWaitUntil(() -> assertOpen(helper, false))
                .thenSucceed();
    }
}
