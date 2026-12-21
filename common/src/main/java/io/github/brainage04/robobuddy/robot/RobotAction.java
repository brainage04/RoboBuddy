package io.github.brainage04.robobuddy.robot;

import org.jetbrains.annotations.Nullable;

/**
 * One-shot animations the server triggers with an entity event. The client starts the matching
 * {@code AnimationState} when the event arrives.
 */
public enum RobotAction {
    REACH_CHEST(120),
    DEPOSIT(121),
    ABSORB(122),
    HARVEST(123),
    PRESS(124),
    WAVE(125);

    private static final RobotAction[] VALUES = values();

    private final byte eventId;

    RobotAction(final int eventId) {
        this.eventId = (byte) eventId;
    }

    public byte eventId() {
        return this.eventId;
    }

    public static @Nullable RobotAction byEvent(final byte eventId) {
        for (final RobotAction action : VALUES) {
            if (action.eventId == eventId) {
                return action;
            }
        }
        return null;
    }

    /** Seconds the pose for this action lasts on the client. */
    public float durationSeconds() {
        return switch (this) {
            case REACH_CHEST, DEPOSIT -> 0.7F;
            case ABSORB -> 1.1F;
            case HARVEST -> 0.8F;
            case PRESS -> 0.5F;
            case WAVE -> 1.4F;
        };
    }
}
