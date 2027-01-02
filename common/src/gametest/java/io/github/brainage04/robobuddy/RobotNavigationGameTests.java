package io.github.brainage04.robobuddy;

import io.github.brainage04.robobuddy.gametest.ServerGameTest;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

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
                "The companion is at " + helper.relativePos(at) + ", not at " + pos);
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
}
