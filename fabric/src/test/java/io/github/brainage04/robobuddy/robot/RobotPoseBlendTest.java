package io.github.brainage04.robobuddy.robot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RobotPoseBlendTest {
    private static final float TOLERANCE = 1.0E-4F;
    private static final int SETTLE_TICKS = 60;

    private static void update(
            final RobotPoseBlend blend,
            final float ticks,
            final EnumRobotEmotion emotion,
            final boolean sitting) {
        blend.update(ticks, emotion, sitting, false, false, 0.0F);
    }

    @Test
    void firstUpdateSnapsToTheState() {
        final RobotPoseBlend blend = new RobotPoseBlend();
        blend.update(5.0F, EnumRobotEmotion.COMBAT_ALERT, true, false, true, 0.5F);
        assertEquals(1.0F, blend.sit(), TOLERANCE);
        assertEquals(1.0F, blend.carry(), TOLERANCE);
        assertEquals(0.0F, blend.sleep(), TOLERANCE);
        assertEquals(0.5F, blend.flinch(), TOLERANCE);
        assertEquals(1.0F, blend.emotion(EnumRobotEmotion.COMBAT_ALERT), TOLERANCE);
        assertEquals(0.0F, blend.emotion(EnumRobotEmotion.IDLE_BLINK), TOLERANCE);
    }

    @Test
    void sittingDownGlidesInsteadOfSnapping() {
        final RobotPoseBlend blend = new RobotPoseBlend();
        update(blend, 0.0F, EnumRobotEmotion.IDLE_BLINK, false);
        float previous = 0.0F;
        boolean sawMiddle = false;
        for (int tick = 1; tick <= SETTLE_TICKS; tick++) {
            update(blend, tick, EnumRobotEmotion.IDLE_BLINK, true);
            final float sit = blend.sit();
            assertTrue(sit >= previous - TOLERANCE, "sit weight only rises");
            assertTrue(sit - previous < 0.5F, "no jump of " + (sit - previous) + " at " + tick);
            sawMiddle |= sit > 0.2F && sit < 0.8F;
            previous = sit;
        }
        assertTrue(sawMiddle, "passes through the middle of the blend");
        assertEquals(1.0F, previous, 0.01F);
    }

    @Test
    void emotionWeightsCrossFadeAndStaySummedToOne() {
        final RobotPoseBlend blend = new RobotPoseBlend();
        update(blend, 0.0F, EnumRobotEmotion.IDLE_BLINK, false);
        for (int tick = 1; tick <= SETTLE_TICKS; tick++) {
            update(blend, tick, EnumRobotEmotion.HURT, false);
            float total = 0.0F;
            for (final EnumRobotEmotion emotion : EnumRobotEmotion.values()) {
                total += blend.emotion(emotion);
            }
            assertEquals(1.0F, total, TOLERANCE, "weights sum to 1 at tick " + tick);
        }
        assertEquals(1.0F, blend.emotion(EnumRobotEmotion.HURT), 0.01F);
        assertEquals(0.0F, blend.emotion(EnumRobotEmotion.IDLE_BLINK), 0.01F);
    }

    @Test
    void sameFrameTwiceChangesNothing() {
        final RobotPoseBlend blend = new RobotPoseBlend();
        update(blend, 0.0F, EnumRobotEmotion.IDLE_BLINK, false);
        update(blend, 3.0F, EnumRobotEmotion.IDLE_BLINK, true);
        final float once = blend.sit();
        update(blend, 3.0F, EnumRobotEmotion.IDLE_BLINK, true);
        assertEquals(once, blend.sit(), 0.0F);
    }

    @Test
    void frameRateDoesNotChangeTheBlend() {
        final RobotPoseBlend slow = new RobotPoseBlend();
        final RobotPoseBlend fast = new RobotPoseBlend();
        update(slow, 0.0F, EnumRobotEmotion.IDLE_BLINK, false);
        update(fast, 0.0F, EnumRobotEmotion.IDLE_BLINK, false);
        for (int tick = 1; tick <= 8; tick++) {
            update(slow, tick, EnumRobotEmotion.HAPPY, true);
            for (int frame = 1; frame <= 6; frame++) {
                update(fast, tick - 1 + frame / 6.0F, EnumRobotEmotion.HAPPY, true);
            }
        }
        assertEquals(slow.sit(), fast.sit(), TOLERANCE);
        assertEquals(
                slow.emotion(EnumRobotEmotion.HAPPY),
                fast.emotion(EnumRobotEmotion.HAPPY),
                TOLERANCE);
    }

    @Test
    void flinchRingsAndSettles() {
        final RobotPoseBlend blend = new RobotPoseBlend();
        blend.update(0.0F, EnumRobotEmotion.IDLE_BLINK, false, false, false, 0.0F);
        float lowest = 0.0F;
        float highest = 0.0F;
        for (int tick = 1; tick <= 4 * SETTLE_TICKS; tick++) {
            blend.update(tick, EnumRobotEmotion.IDLE_BLINK, false, false, false, 1.0F);
            lowest = Math.min(lowest, blend.flinch());
            highest = Math.max(highest, blend.flinch());
        }
        assertTrue(highest > 1.1F, "the flinch overshoots the hit, peak " + highest);
        assertTrue(lowest >= -TOLERANCE, "it never swings the other way when held");
        assertEquals(1.0F, blend.flinch(), 0.01F);
    }
}
