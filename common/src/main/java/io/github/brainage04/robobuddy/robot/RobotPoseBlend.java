package io.github.brainage04.robobuddy.robot;

import org.jetbrains.annotations.NotNull;

/**
 * The client-side weights the model blends its poses with. Posture, carrying and the current
 * emotion each follow their discrete state through a damped spring, so the model glides between
 * idle, walking, carrying, sitting, sleeping and the emotions instead of snapping, at any frame
 * rate. A hurt flinch rings out on an under-damped spring.
 */
public final class RobotPoseBlend {
    /** Natural frequency of the postures: sitting, sleeping and carrying settle in 9 ticks. */
    public static final float POSTURE_OMEGA = 0.45F;

    /** Natural frequency of the emotion cross-fade. */
    public static final float EMOTION_OMEGA = 0.3F;

    /** The flinch rings fast and loosely, so a hit reads as a tremble. */
    public static final float FLINCH_OMEGA = 0.9F;

    public static final float FLINCH_DAMPING = 0.35F;

    private static final float CRITICAL_DAMPING = 1.0F;
    private static final int EMOTION_COUNT = EnumRobotEmotion.values().length;

    private final DampedSpring sit = new DampedSpring(POSTURE_OMEGA, CRITICAL_DAMPING);
    private final DampedSpring sleep = new DampedSpring(POSTURE_OMEGA, CRITICAL_DAMPING);
    private final DampedSpring carry = new DampedSpring(POSTURE_OMEGA, CRITICAL_DAMPING);
    private final DampedSpring flinch = new DampedSpring(FLINCH_OMEGA, FLINCH_DAMPING);
    private final DampedSpring[] emotions = new DampedSpring[EMOTION_COUNT];
    private boolean initialised;
    private float lastTicks;

    public RobotPoseBlend() {
        for (int i = 0; i < EMOTION_COUNT; i++) {
            this.emotions[i] = new DampedSpring(EMOTION_OMEGA, CRITICAL_DAMPING);
        }
    }

    /**
     * Advances every weight to the time {@code ticks} (entity age plus partial tick). The first
     * call, and a call after time ran backwards, snaps to the targets. A call at the same time as
     * the previous one changes nothing.
     */
    public void update(
            final float ticks,
            final @NotNull EnumRobotEmotion emotion,
            final boolean sitting,
            final boolean sleeping,
            final boolean carrying,
            final float hurt) {
        final float elapsed = ticks - this.lastTicks;
        if (!this.initialised || elapsed < 0.0F) {
            this.snap(emotion, sitting, sleeping, carrying, hurt);
            this.initialised = true;
        } else if (elapsed > 0.0F) {
            this.sit.update(sitting ? 1.0F : 0.0F, elapsed);
            this.sleep.update(sleeping ? 1.0F : 0.0F, elapsed);
            this.carry.update(carrying ? 1.0F : 0.0F, elapsed);
            this.flinch.update(hurt, elapsed);
            for (int i = 0; i < EMOTION_COUNT; i++) {
                this.emotions[i].update(i == emotion.ordinal() ? 1.0F : 0.0F, elapsed);
            }
        }
        this.lastTicks = ticks;
    }

    private void snap(
            final EnumRobotEmotion emotion,
            final boolean sitting,
            final boolean sleeping,
            final boolean carrying,
            final float hurt) {
        this.sit.snapTo(sitting ? 1.0F : 0.0F);
        this.sleep.snapTo(sleeping ? 1.0F : 0.0F);
        this.carry.snapTo(carrying ? 1.0F : 0.0F);
        this.flinch.snapTo(hurt);
        for (int i = 0; i < EMOTION_COUNT; i++) {
            this.emotions[i].snapTo(i == emotion.ordinal() ? 1.0F : 0.0F);
        }
    }

    public float sit() {
        return this.sit.value();
    }

    public float sleep() {
        return this.sleep.value();
    }

    public float carry() {
        return this.carry.value();
    }

    public float flinch() {
        return this.flinch.value();
    }

    public float emotion(final @NotNull EnumRobotEmotion emotion) {
        return this.emotions[emotion.ordinal()].value();
    }
}
