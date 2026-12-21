package io.github.brainage04.robobuddy.robot.goal;

import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.RobotMode;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;

/** Vanilla's follow-and-teleport behaviour, active only in {@link RobotMode#FOLLOW}. */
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
        return this.robot.getMode() == RobotMode.FOLLOW && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.robot.getMode() == RobotMode.FOLLOW && super.canContinueToUse();
    }
}
