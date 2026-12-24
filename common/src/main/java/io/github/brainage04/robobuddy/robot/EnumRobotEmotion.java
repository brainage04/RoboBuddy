package io.github.brainage04.robobuddy.robot;

import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/**
 * The face the companion shows. {@link #texturePart()} names the face cell in {@code
 * robot_glow.png} and the face part of the client model.
 */
public enum EnumRobotEmotion {
    IDLE_BLINK,
    HAPPY,
    CURIOUS,
    FOCUSED_WORKING,
    COMBAT_ALERT,
    WORRIED_LOW_HP,
    SLEEPY,
    EATING_ORE,
    HURT;

    private static final EnumRobotEmotion[] VALUES = values();

    private final String texturePart = this.name().toLowerCase(Locale.ROOT);

    public static @NotNull EnumRobotEmotion byId(final int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    public @NotNull String texturePart() {
        return this.texturePart;
    }
}
