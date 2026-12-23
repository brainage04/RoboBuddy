package io.github.brainage04.robobuddy.robot.goal;

import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Walks a companion in WORK mode back to the spot it was put to work at. */
public final class RobotHomeGoal extends Goal {
    private static final double RETURN_DISTANCE_SQR = 25.0;
    private static final double ARRIVED_DISTANCE_SQR = 4.0;

    private final RobotEntity robot;
    private final double speedModifier;

    public RobotHomeGoal(final RobotEntity robot, final double speedModifier) {
        this.robot = robot;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    private @Nullable BlockPos target() {
        return this.robot.isWorking() ? this.robot.getHomePos() : null;
    }

    @Override
    public boolean canUse() {
        final BlockPos home = this.target();
        return home != null
                && !this.robot.isPassenger()
                && this.robot.getTarget() == null
                && home.distToCenterSqr(this.robot.position()) > RETURN_DISTANCE_SQR;
    }

    @Override
    public boolean canContinueToUse() {
        final BlockPos home = this.target();
        return home != null
                && !this.robot.isPassenger()
                && !this.robot.getNavigation().isDone()
                && home.distToCenterSqr(this.robot.position()) > ARRIVED_DISTANCE_SQR;
    }

    @Override
    public void start() {
        final BlockPos home = this.target();
        if (home != null) {
            final Vec3 spot = Vec3.atBottomCenterOf(home);
            this.robot.getNavigation().moveTo(spot.x, spot.y, spot.z, this.speedModifier);
        }
    }

    @Override
    public void stop() {
        this.robot.getNavigation().stop();
    }
}
