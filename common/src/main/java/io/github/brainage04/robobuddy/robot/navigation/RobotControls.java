package io.github.brainage04.robobuddy.robot.navigation;

import io.github.brainage04.pathfinding.PlayerMotion.Input;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.world.entity.ai.control.JumpControl;
import net.minecraft.world.entity.ai.control.MoveControl;

/** Presses a journey's keys as LocalPlayer would, or leaves the robot to the game's controls. */
public final class RobotControls {
    private static final float WALK_SPEED = 0.1F;
    private static final float SPRINT_FACTOR = 1.3F;
    private static final float KEY = 0.98F;
    private static final float SNEAK_FACTOR = 0.3F;

    private RobotControls() {}

    public static final class Move extends MoveControl<RobotEntity> {
        private final RobotEntity robot;
        private boolean driven;

        public Move(final RobotEntity robot) {
            super(robot);
            this.robot = robot;
        }

        @Override
        public void tick() {
            final Input keys = this.robot.keys();
            if (keys == null) {
                if (this.driven) {
                    this.robot.setShiftKeyDown(false);
                    this.robot.setSprinting(false);
                    this.driven = false;
                }
                super.tick();
                return;
            }
            this.driven = true;
            this.operation = Operation.WAIT;
            // A new crouch slows the next tick, a sprint lasts while forward is held, a wall ends
            // it.
            final boolean slow = this.robot.isShiftKeyDown();
            final boolean blocked =
                    this.robot.horizontalCollision && !this.robot.minorHorizontalCollision;
            final boolean sprint =
                    keys.forward()
                            && !blocked
                            && (this.robot.isSprinting() || keys.sprint() && !slow);
            this.robot.setShiftKeyDown(keys.sneak());
            this.robot.setSprinting(sprint);
            this.robot.setYRot((float) keys.yaw());
            this.robot.setSpeed(sprint ? WALK_SPEED * SPRINT_FACTOR : WALK_SPEED);
            this.robot.setXxa(0.0F);
            this.robot.setZza(keys.forward() ? KEY * (slow ? SNEAK_FACTOR : 1.0F) : 0.0F);
        }
    }

    public static final class Jump extends JumpControl {
        private final RobotEntity robot;

        public Jump(final RobotEntity robot) {
            super(robot);
            this.robot = robot;
        }

        @Override
        public void tick() {
            final Input keys = this.robot.keys();
            if (keys == null) {
                super.tick();
            } else {
                this.jump = false;
                this.robot.setJumping(keys.jump());
            }
        }
    }
}
