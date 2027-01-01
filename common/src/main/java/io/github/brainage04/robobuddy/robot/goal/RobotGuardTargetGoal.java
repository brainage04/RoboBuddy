package io.github.brainage04.robobuddy.robot.goal;

import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;

/** In WORK mode the companion also attacks hostile mobs that come within its work area. */
public final class RobotGuardTargetGoal extends NearestAttackableTargetGoal<Monster> {
    private static final int CHECK_INTERVAL = 10;

    public RobotGuardTargetGoal(final RobotEntity robot) {
        super(
                robot,
                Monster.class,
                CHECK_INTERVAL,
                true,
                false,
                (target, level) -> {
                    final BlockPos home = robot.getHomePos();
                    return robot.isWorking()
                            && home != null
                            && !(target instanceof Creeper)
                            && target.blockPosition().closerThan(home, RobotEntity.WORK_RADIUS);
                });
    }
}
