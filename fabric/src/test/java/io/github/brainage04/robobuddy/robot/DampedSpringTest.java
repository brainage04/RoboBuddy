package io.github.brainage04.robobuddy.robot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DampedSpringTest {
    private static final float OMEGA = 0.45F;
    private static final float RINGING_DAMPING = 0.35F;
    private static final float TOLERANCE = 1.0E-4F;
    private static final int SETTLE_TICKS = 40;

    @Test
    void resultDoesNotDependOnHowOftenItIsUpdated() {
        for (final float damping : new float[] {1.0F, RINGING_DAMPING}) {
            final DampedSpring coarse = new DampedSpring(OMEGA, damping);
            final DampedSpring fine = new DampedSpring(OMEGA, damping);
            coarse.snapTo(0.0F);
            fine.snapTo(0.0F);
            for (int tick = 0; tick < 10; tick++) {
                coarse.update(1.0F, 1.0F);
                for (int step = 0; step < 50; step++) {
                    fine.update(1.0F, 1.0F / 50.0F);
                }
            }
            assertEquals(coarse.value(), fine.value(), TOLERANCE, "damping " + damping);
        }
    }

    @Test
    void criticalDampingApproachesWithoutOvershoot() {
        final DampedSpring spring = new DampedSpring(OMEGA, 1.0F);
        spring.snapTo(0.0F);
        float previous = 0.0F;
        for (int tick = 0; tick < SETTLE_TICKS; tick++) {
            final float value = spring.update(1.0F, 1.0F);
            assertTrue(value >= previous - TOLERANCE, "monotonic at tick " + tick);
            assertTrue(value <= 1.0F + TOLERANCE, "no overshoot at tick " + tick);
            previous = value;
        }
        assertEquals(1.0F, previous, 0.01F);
    }

    @Test
    void lowDampingOvershootsThenSettles() {
        final DampedSpring spring = new DampedSpring(OMEGA, RINGING_DAMPING);
        spring.snapTo(0.0F);
        float peak = 0.0F;
        float value = 0.0F;
        for (int tick = 0; tick < 4 * SETTLE_TICKS; tick++) {
            value = spring.update(1.0F, 1.0F);
            peak = Math.max(peak, value);
        }
        assertTrue(peak > 1.1F, "rings past the target, peak " + peak);
        assertEquals(1.0F, value, 0.01F);
    }

    @Test
    void aVeryLongPauseLandsOnTheTarget() {
        final DampedSpring spring = new DampedSpring(OMEGA, 1.0F);
        spring.snapTo(0.0F);
        assertEquals(1.0F, spring.update(1.0F, 100000.0F), TOLERANCE);
    }
}
