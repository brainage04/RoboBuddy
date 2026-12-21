package io.github.brainage04.robobuddy.client.renderer;

import io.github.brainage04.robobuddy.client.model.Wave;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Brightness and tint of the three emissive parts: face screen, chest heart and antenna bulb. */
public final class RobotGlow {
    private static final int AMBER = 0xFFC430;
    private static final int CYAN = 0x5CEEFF;
    private static final int ALARM_RED = 0xFF3C28;
    private static final int ABSORB_GREEN = 0xB4FFC8;
    private static final int MAX_ALPHA = 255;

    private static final float SLEEPING_FACE_ALPHA = 0.5F;
    private static final float WORRIED_FACE_DIM_ALPHA = 0.55F;

    private static final Wave FLICKER = new Wave(3.1F, 1.0F);
    private static final float FLICKER_THRESHOLD = 0.4F;

    private static final float HEART_BASE = 0.65F;
    private static final float HEART_DEPTH = 0.35F;
    private static final float HEART_RESTING_RATE = 0.16F;
    private static final float HEART_EXCITED_RATE = 0.5F;
    private static final float HEART_EXCITED_BOOST = 0.15F;
    private static final float HEART_RATE_FLOOR = 0.6F;
    private static final float HEART_RATE_RANGE = 0.4F;
    private static final float HEART_DIM_FLOOR = 0.7F;
    private static final float HEART_DIM_RANGE = 0.3F;
    private static final Wave HEART_SLEEPING = new Wave(0.06F, 0.2F);
    private static final float HEART_SLEEPING_BASE = 0.4F;
    private static final float HEART_LOW_BRIGHTNESS = 0.7F;
    private static final float HEART_LOW_FLOOR = 0.35F;
    private static final float HEART_LOW_HEALTH_GAIN = 2.0F;
    private static final float HEART_LOW_OFF = 0.18F;

    private static final float BULB_ALERT_ON = 1.0F;
    private static final float BULB_ALERT_OFF = 0.35F;
    private static final Wave BULB_ALERT = new Wave(0.9F, 1.0F);
    private static final float BULB_WORRIED_ON = 0.6F;
    private static final float BULB_WORRIED_OFF = 0.12F;
    private static final float BULB_SLEEPY_BASE = 0.3F;
    private static final Wave BULB_SLEEPY = new Wave(0.06F, 0.15F);
    private static final float BULB_FOCUSED_BASE = 0.85F;
    private static final Wave BULB_FOCUSED = new Wave(0.7F, 0.15F);
    private static final float BULB_CURIOUS_BASE = 0.6F;
    private static final Wave BULB_CURIOUS = new Wave(0.4F, 0.4F);
    private static final float BULB_EXCITED_BASE = 0.8F;
    private static final Wave BULB_EXCITED = new Wave(0.8F, 0.2F);
    private static final float BULB_IDLE_BASE = 0.7F;
    private static final Wave BULB_IDLE = new Wave(0.1F, 0.3F);

    private RobotGlow() {}

    private static boolean flicker(final float ticks) {
        return FLICKER.at(ticks) > FLICKER_THRESHOLD;
    }

    public static int faceColor(final RobotRenderState state) {
        float alpha = 1.0F;
        if (state.sleeping) {
            alpha = SLEEPING_FACE_ALPHA;
        } else if (state.lowHealth) {
            alpha = flicker(state.ageInTicks) ? 1.0F : WORRIED_FACE_DIM_ALPHA;
        }
        return ARGB.white(alpha);
    }

    /**
     * The heart beats slower and dimmer as health falls, flutters at low health and races when
     * happy.
     */
    public static float heartBrightness(final RobotRenderState state) {
        final float t = state.ageInTicks;
        if (state.sleeping) {
            return HEART_SLEEPING_BASE + HEART_SLEEPING.at(t);
        }
        if (state.lowHealth) {
            return flicker(t)
                    ? HEART_LOW_BRIGHTNESS
                            * Math.max(
                                    HEART_LOW_FLOOR, state.healthFraction * HEART_LOW_HEALTH_GAIN)
                    : HEART_LOW_OFF;
        }
        final boolean excited =
                state.emotion == EnumRobotEmotion.HAPPY
                        || state.emotion == EnumRobotEmotion.EATING_ORE;
        final float rate =
                excited
                        ? HEART_EXCITED_RATE
                        : HEART_RESTING_RATE
                                * (HEART_RATE_FLOOR + HEART_RATE_RANGE * state.healthFraction);
        final float beat = HEART_BASE + HEART_DEPTH * Mth.sin(t * rate);
        return excited
                ? Math.min(1.0F, beat + HEART_EXCITED_BOOST)
                : beat * (HEART_DIM_FLOOR + HEART_DIM_RANGE * state.healthFraction);
    }

    public static int heartColor(final RobotRenderState state) {
        return ARGB.white(Mth.clamp(heartBrightness(state), 0.0F, 1.0F));
    }

    public static int bulbRgb(final RobotRenderState state) {
        return switch (state.emotion) {
            case HAPPY -> CYAN;
            case COMBAT_ALERT -> ALARM_RED;
            case EATING_ORE -> ABSORB_GREEN;
            default -> AMBER;
        };
    }

    /** The bulb pulses with the emotion: fast when alert, slow and dim when sleepy or hurt. */
    public static float bulbBrightness(final RobotRenderState state) {
        final float t = state.ageInTicks;
        return switch (state.emotion) {
            case COMBAT_ALERT -> BULB_ALERT.positive(t) ? BULB_ALERT_ON : BULB_ALERT_OFF;
            case WORRIED_LOW_HP -> flicker(t) ? BULB_WORRIED_ON : BULB_WORRIED_OFF;
            case SLEEPY -> BULB_SLEEPY_BASE + BULB_SLEEPY.at(t);
            case FOCUSED_WORKING -> BULB_FOCUSED_BASE + BULB_FOCUSED.at(t);
            case CURIOUS -> BULB_CURIOUS_BASE + BULB_CURIOUS.at(t);
            case HAPPY, EATING_ORE -> BULB_EXCITED_BASE + BULB_EXCITED.at(t);
            default -> BULB_IDLE_BASE + BULB_IDLE.at(t);
        };
    }

    public static int bulbColor(final RobotRenderState state) {
        return ARGB.color(
                (int) (Mth.clamp(bulbBrightness(state), 0.0F, 1.0F) * MAX_ALPHA), bulbRgb(state));
    }
}
