package io.github.brainage04.robobuddy.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.robobuddy.client.model.RobotModel;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderState;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;

/** Poses the baked model the way the renderer does and checks what a player would see. */
class RobotModelAnimationTest {
    private static final float QUARTER_TURN = (float) (Math.PI / 2.0);
    private static final float SPEED = 1.0F;
    private static final int IDLE_CYCLE = 420;

    private final ModelPart root = RobotModel.createLayer(RobotModel.EnumLayer.BODY).bakeRoot();
    private final RobotModel model = new RobotModel(this.root, RobotModel.EnumLayer.BODY);
    private final ModelPart rig = this.root.getChild("rig");
    private final ModelPart body = this.rig.getChild("body");
    private final ModelPart head = this.body.getChild("head");
    private final ModelPart rightArm = this.body.getChild("right_arm");
    private final ModelPart leftArm = this.body.getChild("left_arm");
    private final ModelPart rightLeg = this.rig.getChild("right_leg");
    private final ModelPart leftLeg = this.rig.getChild("left_leg");

    private RobotRenderState pose(final EnumRobotEmotion emotion) {
        final RobotRenderState state = new RobotRenderState();
        state.emotion = emotion;
        state.ageInTicks = IDLE_CYCLE / 2.0F;
        return state;
    }

    private void show(final RobotRenderState state) {
        this.model.setupAnim(state);
    }

    private int visibleFaces() {
        int visible = 0;
        for (final String name : RobotModel.faceCells().keySet()) {
            if (this.head.getChild("face_" + name).visible) {
                visible++;
            }
        }
        return visible;
    }

    @Test
    void exactlyOneFaceShowsAndItMatchesTheEmotion() {
        for (final EnumRobotEmotion emotion : EnumRobotEmotion.values()) {
            final RobotRenderState state = this.pose(emotion);
            state.ageInTicks = 40.0F;
            this.show(state);
            assertEquals(1, this.visibleFaces(), emotion + " must show exactly one face");
            final String expected =
                    emotion == EnumRobotEmotion.IDLE_BLINK ? "idle" : emotion.texturePart();
            assertTrue(
                    this.head.getChild("face_" + expected).visible,
                    emotion + " shows face_" + expected);
        }
    }

    @Test
    void idleFaceBlinksBriefly() {
        int closed = 0;
        final int period = 80;
        for (int tick = 0; tick < period; tick++) {
            final RobotRenderState state = this.pose(EnumRobotEmotion.IDLE_BLINK);
            state.ageInTicks = tick;
            this.show(state);
            if (this.head.getChild("face_idle_blink").visible) {
                closed++;
            }
        }
        assertTrue(closed > 0 && closed < period / 8, "a blink lasts a few ticks, saw " + closed);
    }

    @Test
    void lowHealthSwapsTheChestHeart() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.WORRIED_LOW_HP);
        this.show(state);
        assertTrue(this.body.getChild("heart").visible);
        state.lowHealth = true;
        this.show(state);
        assertFalse(this.body.getChild("heart").visible);
        assertTrue(this.body.getChild("heart_low").visible);
    }

    @Test
    void legsSwingInOppositionWhileWalking() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.IDLE_BLINK);
        state.walkAnimationSpeed = SPEED;
        for (int step = 1; step < 10; step++) {
            state.walkAnimationPos = step * 0.7F;
            this.show(state);
            assertTrue(
                    this.rightLeg.xRot * this.leftLeg.xRot <= 0.0F,
                    "legs swing against each other");
            assertTrue(this.rightArm.xRot * this.rightLeg.xRot <= 0.0F, "arms swing against legs");
        }
    }

    @Test
    void carriedItemsPutBothArmsOut() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.FOCUSED_WORKING);
        state.carrying = true;
        this.show(state);
        assertTrue(this.rightArm.xRot < -1.0F && this.leftArm.xRot < -1.0F);
    }

    @Test
    void sleepingLaysTheRobotOnItsBack() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.SLEEPY);
        state.sleeping = true;
        this.show(state);
        assertEquals(-QUARTER_TURN, this.rig.xRot, 1.0E-4F);
        assertTrue(
                this.rig.y < this.root.getChild("rig").getInitialPose().y(),
                "lying robot rests on the ground");
    }

    @Test
    void sittingCrouchesWithLegsForward() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.IDLE_BLINK);
        state.sitting = true;
        this.show(state);
        assertEquals(-QUARTER_TURN, this.rightLeg.xRot, 1.0E-4F);
        assertTrue(this.rig.y > this.rig.getInitialPose().y());
    }

    @Test
    void eachActionMovesTheModelAndEndsCleanly() {
        for (final EnumRobotAction action : EnumRobotAction.values()) {
            final RobotRenderState idle = this.pose(EnumRobotEmotion.IDLE_BLINK);
            this.show(idle);
            final float baseline = this.snapshot();
            final RobotRenderState acting = this.pose(EnumRobotEmotion.IDLE_BLINK);
            acting.actionSeconds[action.ordinal()] = action.durationSeconds() / 2.0F;
            this.show(acting);
            assertNotEquals(baseline, this.snapshot(), action + " must change the pose");
            final RobotRenderState finished = this.pose(EnumRobotEmotion.IDLE_BLINK);
            finished.actionSeconds[action.ordinal()] = action.durationSeconds() * 2.0F;
            this.show(finished);
            assertEquals(baseline, this.snapshot(), 1.0E-5F, action + " must end");
        }
    }

    @Test
    void waveRaisesTheRightArmOverTheHead() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.HAPPY);
        state.actionSeconds[EnumRobotAction.WAVE.ordinal()] =
                EnumRobotAction.WAVE.durationSeconds() / 2.0F;
        this.show(state);
        assertTrue(this.rightArm.zRot > QUARTER_TURN);
    }

    @Test
    void attackLungesForward() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.COMBAT_ALERT);
        state.swingAnimation = 0.5F;
        this.show(state);
        assertTrue(this.rig.z < 0.0F && this.rightArm.xRot < -1.5F && this.body.xRot > 0.3F);
    }

    @Test
    void hurtRecoilsBackwards() {
        final RobotRenderState state = this.pose(EnumRobotEmotion.IDLE_BLINK);
        this.show(state);
        final float calm = this.body.xRot;
        state.hurt = 1.0F;
        this.show(state);
        assertTrue(this.body.xRot < calm);
    }

    @Test
    void idleAnimationsTakeTurns() {
        boolean tilted = false;
        boolean looked = false;
        boolean stretched = false;
        for (int tick = 0; tick < IDLE_CYCLE; tick++) {
            final RobotRenderState state = this.pose(EnumRobotEmotion.IDLE_BLINK);
            state.ageInTicks = tick;
            this.show(state);
            tilted |= Math.abs(this.head.zRot) > 0.3F;
            looked |= Math.abs(this.head.yRot) > 0.3F;
            stretched |= this.rightArm.xRot < -2.0F;
        }
        assertTrue(
                tilted && looked && stretched,
                "tilt " + tilted + " look " + looked + " stretch " + stretched);
    }

    @Test
    void everyStateProducesFinitePoses() {
        for (final EnumRobotEmotion emotion : EnumRobotEmotion.values()) {
            for (int variant = 0; variant < 3; variant++) {
                final RobotRenderState state = this.pose(emotion);
                state.sleeping = variant == 1;
                state.sitting = variant == 2;
                state.walkAnimationSpeed = SPEED;
                state.walkAnimationPos = 3.0F;
                state.carrying = emotion == EnumRobotEmotion.FOCUSED_WORKING;
                this.show(state);
                assertTrue(Float.isFinite(this.snapshot()), emotion + " variant " + variant);
            }
        }
    }

    private float snapshot() {
        float total = 0.0F;
        for (final ModelPart part :
                new ModelPart[] {
                    this.rig,
                    this.body,
                    this.head,
                    this.rightArm,
                    this.leftArm,
                    this.rightLeg,
                    this.leftLeg
                }) {
            total +=
                    part.x
                            + part.y
                            + part.z
                            + part.xRot * 3.0F
                            + part.yRot * 5.0F
                            + part.zRot * 7.0F;
        }
        return total;
    }
}
