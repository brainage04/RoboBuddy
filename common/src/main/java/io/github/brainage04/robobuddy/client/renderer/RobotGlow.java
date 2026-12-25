package io.github.brainage04.robobuddy.client.renderer;

import io.github.brainage04.robobuddy.client.model.Wave;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/**
 * Brightness and tint of the three emissive parts: face screen, chest heart and antenna bulb. Every
 * value is blended with the emotion weights of the render state, so the lights fade from one mood
 * into the next.
 */
public final class RobotGlow {
    private static final int AMBER = 0xFFC430;
    private static final int CYAN = 0x5CEEFF;
    private static final int ALARM_RED = 0xFF3C28;
    private static final int ABSORB_GREEN = 0xB4FFC8;
    private static final int HURT_BLUE = 0x6E8CFF;
    private static final int RGB_MASK = 0xFFFFFF;
    private static final int MAX_ALPHA = 255;
    private static final EnumRobotEmotion[] EMOTIONS = EnumRobotEmotion.values();

    private static final float SLEEPING_FACE_ALPHA = 0.5F;
    private static final float WORRIED_FACE_DIM_ALPHA = 0.55F;
    private static final float HURT_FACE_DIM_ALPHA = 0.35F;

    private static final Wave FLICKER = new Wave(3.1F, 1.0F);
    private static final float FLICKER_THRESHOLD = 0.4F;
    private static final Wave HURT_FLICKER = new Wave(5.3F, 1.0F);
    private static final float HURT_FLICKER_THRESHOLD = 0.0F;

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
    private static final float HEART_LOW_BRIGHTNESS = 0.8F;
    private static final float HEART_LOW_OFF = 0.12F;
    private static final float HEART_HURT_ON = 0.4F;
    private static final float HEART_HURT_OFF = 0.06F;

    /** A white heart is dimmed to this, or its shine could not be lighter than the heart. */
    private static final float HEART_MAX_LUMINANCE = 0.85F;

    /** A black heart is lit up to this, or it could not be seen on the dark chest. */
    private static final float HEART_MIN_LUMINANCE = 0.2F;

    private static final float HEART_SHINE_WHITENESS = 0.6F;

    private static final float BULB_ALERT_ON = 1.0F;
    private static final float BULB_ALERT_OFF = 0.35F;
    private static final Wave BULB_ALERT = new Wave(0.9F, 1.0F);
    private static final float BULB_WORRIED_ON = 0.6F;
    private static final float BULB_WORRIED_OFF = 0.12F;
    private static final float BULB_HURT_ON = 0.3F;
    private static final float BULB_HURT_OFF = 0.03F;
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

    private static boolean hurtFlicker(final float ticks) {
        return HURT_FLICKER.at(ticks) > HURT_FLICKER_THRESHOLD;
    }

    private static float unit(final float weight) {
        return Mth.clamp(weight, 0.0F, 1.0F);
    }

    public static int faceColor(final RobotRenderState state) {
        final float t = state.ageInTicks;
        float awake = 1.0F;
        if (state.lowHealth) {
            awake = flicker(t) ? 1.0F : WORRIED_FACE_DIM_ALPHA;
        }
        final float hurt = state.emotionWeight(EnumRobotEmotion.HURT);
        awake = Mth.lerp(hurt, awake, hurtFlicker(t) ? 1.0F : HURT_FACE_DIM_ALPHA);
        return ARGB.white(Mth.lerp(unit(state.sleepWeight), awake, SLEEPING_FACE_ALPHA));
    }

    /**
     * The heart beats slower and dimmer as health falls, flutters at low health, races when happy
     * and stutters when hurt.
     */
    public static float heartBrightness(final RobotRenderState state) {
        final float t = state.ageInTicks;
        float awake;
        if (state.lowHealth) {
            awake = flicker(t) ? HEART_LOW_BRIGHTNESS : HEART_LOW_OFF;
        } else {
            final float excited =
                    state.emotionWeight(EnumRobotEmotion.HAPPY)
                            + state.emotionWeight(EnumRobotEmotion.EATING_ORE);
            final float rate =
                    HEART_RESTING_RATE
                            * (HEART_RATE_FLOOR + HEART_RATE_RANGE * state.healthFraction);
            final float resting =
                    (HEART_BASE + HEART_DEPTH * Mth.sin(t * rate))
                            * (HEART_DIM_FLOOR + HEART_DIM_RANGE * state.healthFraction);
            final float racing =
                    Math.min(
                            1.0F,
                            HEART_BASE
                                    + HEART_DEPTH * Mth.sin(t * HEART_EXCITED_RATE)
                                    + HEART_EXCITED_BOOST);
            awake = Mth.lerp(unit(excited), resting, racing);
        }
        awake =
                Mth.lerp(
                        state.emotionWeight(EnumRobotEmotion.HURT),
                        awake,
                        hurtFlicker(t) ? HEART_HURT_ON : HEART_HURT_OFF);
        return Mth.lerp(unit(state.sleepWeight), awake, HEART_SLEEPING_BASE + HEART_SLEEPING.at(t));
    }

    public static int heartColor(final RobotRenderState state) {
        return ARGB.color(
                heartAlpha(state), state.dye == null ? RGB_MASK : dyedHeartRgb(state.dye));
    }

    /** The lighter pixel of a dyed heart. The texture of the undyed heart has its own. */
    public static int heartShineColor(final RobotRenderState state) {
        if (state.dye == null) {
            return 0;
        }
        return ARGB.color(
                heartAlpha(state),
                ARGB.srgbLerp(HEART_SHINE_WHITENESS, dyedHeartRgb(state.dye), RGB_MASK));
    }

    private static int heartAlpha(final RobotRenderState state) {
        return (int) (Mth.clamp(heartBrightness(state), 0.0F, 1.0F) * MAX_ALPHA);
    }

    private static int dyedHeartRgb(final DyeColor dye) {
        final int rgb = dyeRgb(dye);
        final float luminance = (float) ARGB.red(ARGB.greyscale(rgb)) / MAX_ALPHA;
        final float shown = Mth.clamp(luminance, HEART_MIN_LUMINANCE, HEART_MAX_LUMINANCE);
        return ARGB.scaleRGB(rgb, shown / luminance) & RGB_MASK;
    }

    private static int dyeRgb(final DyeColor dye) {
        return dye.getTextureDiffuseColor() & RGB_MASK;
    }

    private static int emotionRgb(final EnumRobotEmotion emotion, final @Nullable DyeColor dye) {
        if (emotion == EnumRobotEmotion.COMBAT_ALERT) {
            return ALARM_RED;
        }
        if (dye != null) {
            return dyeRgb(dye);
        }
        return switch (emotion) {
            case HAPPY -> CYAN;
            case EATING_ORE -> ABSORB_GREEN;
            case HURT -> HURT_BLUE;
            default -> AMBER;
        };
    }

    /**
     * The bulb colour: the alarm red for combat, the dye accent when dyed, else the emotion's own
     * colour, blended across the emotions the companion is moving between.
     */
    public static int bulbRgb(final RobotRenderState state) {
        float red = 0.0F;
        float green = 0.0F;
        float blue = 0.0F;
        float total = 0.0F;
        for (final EnumRobotEmotion emotion : EMOTIONS) {
            final float w = state.emotionWeight(emotion);
            if (w <= 0.0F) {
                continue;
            }
            final int rgb = emotionRgb(emotion, state.dye);
            red += w * ARGB.red(rgb);
            green += w * ARGB.green(rgb);
            blue += w * ARGB.blue(rgb);
            total += w;
        }
        if (total <= 0.0F) {
            return emotionRgb(state.emotion, state.dye);
        }
        return ARGB.color(
                        0,
                        Math.round(red / total),
                        Math.round(green / total),
                        Math.round(blue / total))
                & RGB_MASK;
    }

    private static float emotionBrightness(final EnumRobotEmotion emotion, final float t) {
        return switch (emotion) {
            case COMBAT_ALERT -> BULB_ALERT.positive(t) ? BULB_ALERT_ON : BULB_ALERT_OFF;
            case WORRIED_LOW_HP -> flicker(t) ? BULB_WORRIED_ON : BULB_WORRIED_OFF;
            case HURT -> hurtFlicker(t) ? BULB_HURT_ON : BULB_HURT_OFF;
            case SLEEPY -> BULB_SLEEPY_BASE + BULB_SLEEPY.at(t);
            case FOCUSED_WORKING -> BULB_FOCUSED_BASE + BULB_FOCUSED.at(t);
            case CURIOUS -> BULB_CURIOUS_BASE + BULB_CURIOUS.at(t);
            case HAPPY, EATING_ORE -> BULB_EXCITED_BASE + BULB_EXCITED.at(t);
            default -> BULB_IDLE_BASE + BULB_IDLE.at(t);
        };
    }

    /** The bulb pulses with the emotion: fast when alert, slow and dim when sleepy or hurt. */
    public static float bulbBrightness(final RobotRenderState state) {
        final float t = state.ageInTicks;
        float brightness = 0.0F;
        float total = 0.0F;
        for (final EnumRobotEmotion emotion : EMOTIONS) {
            final float w = state.emotionWeight(emotion);
            if (w <= 0.0F) {
                continue;
            }
            brightness += w * emotionBrightness(emotion, t);
            total += w;
        }
        return total <= 0.0F ? emotionBrightness(state.emotion, t) : brightness / total;
    }

    public static int bulbColor(final RobotRenderState state) {
        return ARGB.color(
                (int) (Mth.clamp(bulbBrightness(state), 0.0F, 1.0F) * MAX_ALPHA), bulbRgb(state));
    }
}
