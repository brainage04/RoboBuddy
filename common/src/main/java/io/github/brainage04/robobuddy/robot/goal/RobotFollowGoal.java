package io.github.brainage04.robobuddy.robot.goal;

import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;

/** Vanilla's follow-and-teleport behaviour, active only in {@link EnumRobotMode#FOLLOW}. */
public final class RobotFollowGoal extends FollowOwnerGoal {
    private final RobotEntity robot;

    public RobotFollowGoal(
            final RobotEntity robot,
            final double speedModifier,
            final float startDistance,
            final float stopDistance) {
        super(robot, speedModifier, startDistance, stopDistance);
        this.robot = robot;
    }

    @Override
    public boolean canUse() {
        return this.robot.getMode() == EnumRobotMode.FOLLOW && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.robot.getMode() == EnumRobotMode.FOLLOW && super.canContinueToUse();
    }
}
