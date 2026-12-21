package io.github.brainage04.robobuddy.robot;

import org.jetbrains.annotations.Nullable;

/**
 * One-shot animations the server triggers with an entity event. The client starts the matching
 * {@code AnimationState} when the event arrives.
 */
public enum EnumRobotAction {
    REACH_CHEST(120, 0.7F),
    DEPOSIT(121, 0.7F),
    ABSORB(122, 1.1F),
    HARVEST(123, 0.8F),
    PRESS(124, 0.5F),
    WAVE(125, 1.4F);

    private static final EnumRobotAction[] VALUES = values();

    private final byte eventId;
    private final float durationSeconds;

    EnumRobotAction(final int eventId, final float durationSeconds) {
        this.eventId = (byte) eventId;
        this.durationSeconds = durationSeconds;
    }

    public byte eventId() {
        return this.eventId;
    }

    public static @Nullable EnumRobotAction byEvent(final byte eventId) {
        for (final EnumRobotAction action : VALUES) {
            if (action.eventId == eventId) {
                return action;
            }
        }
        return null;
    }

    /** Seconds the pose for this action lasts on the client. */
    public float durationSeconds() {
        return this.durationSeconds;
    }
}
