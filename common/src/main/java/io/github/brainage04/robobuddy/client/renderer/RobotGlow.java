package io.github.brainage04.robobuddy.client.renderer;

import io.github.brainage04.robobuddy.robot.RobotEmotion;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Brightness and tint of the three emissive parts: face screen, chest heart and antenna bulb. */
public final class RobotGlow {
    private static final int AMBER = 0xFFC430;
    private static final int CYAN = 0x5CEEFF;
    private static final int ALARM_RED = 0xFF3C28;
    private static final int ABSORB_GREEN = 0xB4FFC8;

    private static final float SLEEPING_FACE_ALPHA = 0.5F;
    private static final float HEART_RESTING_RATE = 0.16F;
    private static final float HEART_EXCITED_RATE = 0.5F;
    private static final float HEART_SLEEPING_RATE = 0.06F;
    private static final float FLICKER_RATE = 3.1F;
    private static final float FLICKER_THRESHOLD = 0.4F;

    private RobotGlow() {}

    public static int faceColor(final RobotRenderState state) {
        float alpha = 1.0F;
        if (state.sleeping) {
            alpha = SLEEPING_FACE_ALPHA;
        } else if (state.emotion == RobotEmotion.WORRIED_LOW_HP) {
            alpha = flicker(state.ageInTicks) ? 1.0F : 0.55F;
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
            return 0.4F + 0.2F * Mth.sin(t * HEART_SLEEPING_RATE);
        }
        if (state.lowHealth) {
            return flicker(t) ? 0.7F * Math.max(0.35F, state.healthFraction * 2.0F) : 0.18F;
        }
        final boolean excited =
                state.emotion == RobotEmotion.HAPPY || state.emotion == RobotEmotion.EATING_ORE;
        final float rate =
                excited
                        ? HEART_EXCITED_RATE
                        : HEART_RESTING_RATE * (0.6F + 0.4F * state.healthFraction);
        final float base = 0.65F + 0.35F * Mth.sin(t * rate);
        return excited ? Math.min(1.0F, base + 0.15F) : base * (0.7F + 0.3F * state.healthFraction);
    }

    public static int heartColor(final RobotRenderState state) {
        return ARGB.white(Mth.clamp(heartBrightness(state), 0.0F, 1.0F));
    }

    public static int bulbRgb(final RobotEmotion emotion) {
        return switch (emotion) {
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
            case COMBAT_ALERT -> Mth.sin(t * 0.9F) > 0.0F ? 1.0F : 0.35F;
            case WORRIED_LOW_HP -> flicker(t) ? 0.6F : 0.12F;
            case SLEEPY -> 0.3F + 0.15F * Mth.sin(t * HEART_SLEEPING_RATE);
            case FOCUSED_WORKING -> 0.85F + 0.15F * Mth.sin(t * 0.7F);
            case CURIOUS -> 0.6F + 0.4F * Mth.sin(t * 0.4F);
            case HAPPY, EATING_ORE -> 0.8F + 0.2F * Mth.sin(t * 0.8F);
            default -> 0.7F + 0.3F * Mth.sin(t * 0.1F);
        };
    }

    public static int bulbColor(final RobotRenderState state) {
        return ARGB.color(
                (int) (Mth.clamp(bulbBrightness(state), 0.0F, 1.0F) * 255.0F),
                bulbRgb(state.emotion));
    }

    private static boolean flicker(final float t) {
        return Mth.sin(t * FLICKER_RATE) > FLICKER_THRESHOLD;
    }
}
