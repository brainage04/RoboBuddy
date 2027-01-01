package io.github.brainage04.robobuddy.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.robobuddy.client.renderer.RobotGlow;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderState;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

class RobotGlowTest {
    private static final int SAMPLE_TICKS = 400;
    private static final int RGB_MASK = 0xFFFFFF;
    private static final int ALARM_RED = 0xFF3C28;
    private static final int VISIBLE_SHINE = 20;

    private static RobotRenderState state(final EnumRobotEmotion emotion, final float health) {
        final RobotRenderState state = new RobotRenderState();
        state.emotion = emotion;
        state.healthFraction = health;
        state.lowHealth = health <= 0.3F;
        state.snapPose();
        return state;
    }

    private static float averageHeart(final RobotRenderState state) {
        float total = 0.0F;
        for (int tick = 0; tick < SAMPLE_TICKS; tick++) {
            state.ageInTicks = tick;
            total += RobotGlow.heartBrightness(state);
        }
        return total / SAMPLE_TICKS;
    }

    @Test
    void heartDimsAsHealthFalls() {
        final float healthy = averageHeart(state(EnumRobotEmotion.IDLE_BLINK, 1.0F));
        final float hurt = averageHeart(state(EnumRobotEmotion.IDLE_BLINK, 0.5F));
        final float critical = averageHeart(state(EnumRobotEmotion.WORRIED_LOW_HP, 0.1F));
        assertTrue(healthy > hurt, "healthy " + healthy + " vs hurt " + hurt);
        assertTrue(hurt > critical, "hurt " + hurt + " vs critical " + critical);
    }

    @Test
    void heartFlickersOffAtLowHealth() {
        final RobotRenderState state = state(EnumRobotEmotion.WORRIED_LOW_HP, 0.1F);
        float min = Float.MAX_VALUE;
        float max = 0.0F;
        for (int tick = 0; tick < SAMPLE_TICKS; tick++) {
            state.ageInTicks = tick;
            final float brightness = RobotGlow.heartBrightness(state);
            min = Math.min(min, brightness);
            max = Math.max(max, brightness);
        }
        assertTrue(max - min > 0.2F, "the low-health heart must visibly flicker");
    }

    @Test
    void heartBeatsAreAlwaysAValidBrightness() {
        for (final EnumRobotEmotion emotion : EnumRobotEmotion.values()) {
            for (final float health : new float[] {1.0F, 0.6F, 0.2F, 0.0F}) {
                final RobotRenderState state = state(emotion, health);
                state.sleeping = emotion == EnumRobotEmotion.SLEEPY;
                state.snapPose();
                for (int tick = 0; tick < SAMPLE_TICKS; tick++) {
                    state.ageInTicks = tick;
                    final float brightness = RobotGlow.heartBrightness(state);
                    assertTrue(
                            brightness >= -0.001F && brightness <= 1.5F,
                            emotion + " " + brightness);
                    assertTrue(
                            RobotGlow.bulbBrightness(state) >= -0.001F
                                    && RobotGlow.bulbBrightness(state) <= 1.5F);
                }
            }
        }
    }

    @Test
    void antennaBulbChangesColourWithTheEmotion() {
        final int idle = RobotGlow.bulbRgb(state(EnumRobotEmotion.IDLE_BLINK, 1.0F));
        final int combat = RobotGlow.bulbRgb(state(EnumRobotEmotion.COMBAT_ALERT, 1.0F));
        final int happy = RobotGlow.bulbRgb(state(EnumRobotEmotion.HAPPY, 1.0F));
        final int eating = RobotGlow.bulbRgb(state(EnumRobotEmotion.EATING_ORE, 1.0F));
        assertNotEquals(idle, combat);
        assertNotEquals(idle, happy);
        assertNotEquals(idle, eating);
        assertTrue(ARGB.red(combat) > ARGB.blue(combat), "combat is red");
        assertTrue(ARGB.blue(happy) > ARGB.red(happy), "happy is cyan");
    }

    @Test
    void dyeTintsTheBulbForEveryMoodButTheAlarm() {
        for (final DyeColor dye : DyeColor.values()) {
            final int accent = dye.getTextureDiffuseColor() & RGB_MASK;
            for (final EnumRobotEmotion emotion : EnumRobotEmotion.values()) {
                final RobotRenderState state = state(emotion, 1.0F);
                state.dye = dye;
                final int bulb = RobotGlow.bulbRgb(state) & RGB_MASK;
                if (emotion == EnumRobotEmotion.COMBAT_ALERT) {
                    assertEquals(ALARM_RED, bulb, "the alarm stays red for " + dye);
                } else {
                    assertEquals(accent, bulb, emotion + " glows " + dye);
                }
            }
        }
    }

    @Test
    void undyedHeartKeepsItsTextureColour() {
        final RobotRenderState plain = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
        assertEquals(RGB_MASK, RobotGlow.heartColor(plain) & RGB_MASK);
        assertEquals(0, ARGB.alpha(RobotGlow.heartShineColor(plain)));
    }

    @Test
    void heartHasTheColourOfItsDyeAndALighterShine() {
        for (final DyeColor dye : DyeColor.values()) {
            final RobotRenderState dyed = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
            dyed.dye = dye;
            final int heart = RobotGlow.heartColor(dyed);
            final int shine = RobotGlow.heartShineColor(dyed);
            if (dye != DyeColor.WHITE && dye != DyeColor.BLACK) {
                assertEquals(
                        dye.getTextureDiffuseColor() & RGB_MASK, heart & RGB_MASK, dye.toString());
            }
            assertEquals(ARGB.alpha(heart), ARGB.alpha(shine), dye.toString());
            assertTrue(
                    ARGB.red(ARGB.greyscale(shine)) - ARGB.red(ARGB.greyscale(heart))
                            >= VISIBLE_SHINE,
                    dye + " heart " + ARGB.red(ARGB.greyscale(heart)));
        }
    }

    @Test
    void blackHeartIsLighterThanItsDyeButDarkerThanGray() {
        final int black = heartLuminance(DyeColor.BLACK);
        assertTrue(
                black > ARGB.red(ARGB.greyscale(DyeColor.BLACK.getTextureDiffuseColor())),
                "black " + black);
        assertTrue(heartLuminance(DyeColor.GRAY) - black >= VISIBLE_SHINE, "black " + black);
    }

    private static int heartLuminance(final DyeColor dye) {
        final RobotRenderState dyed = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
        dyed.dye = dye;
        return ARGB.red(ARGB.greyscale(RobotGlow.heartColor(dyed)));
    }

    @Test
    void hurtLedIsDimmerThanIdleAndFlickers() {
        final RobotRenderState hurt = state(EnumRobotEmotion.HURT, 1.0F);
        final RobotRenderState idle = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
        float hurtTotal = 0.0F;
        float idleTotal = 0.0F;
        float min = Float.MAX_VALUE;
        float max = 0.0F;
        for (int tick = 0; tick < SAMPLE_TICKS; tick++) {
            hurt.ageInTicks = tick;
            idle.ageInTicks = tick;
            final float brightness = RobotGlow.bulbBrightness(hurt);
            hurtTotal += brightness;
            idleTotal += RobotGlow.bulbBrightness(idle);
            min = Math.min(min, brightness);
            max = Math.max(max, brightness);
        }
        assertTrue(hurtTotal < idleTotal / 2.0F, "hurt " + hurtTotal + " idle " + idleTotal);
        assertTrue(max - min > 0.2F, "the hurt LED stutters on and off");
    }

    @Test
    void bulbColourFadesFromOneMoodToTheNext() {
        final RobotRenderState state = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
        final int idle = RobotGlow.bulbRgb(state);
        state.emotionWeights[EnumRobotEmotion.IDLE_BLINK.ordinal()] = 0.5F;
        state.emotionWeights[EnumRobotEmotion.COMBAT_ALERT.ordinal()] = 0.5F;
        final int mixed = RobotGlow.bulbRgb(state);
        state.snapPose();
        state.emotion = EnumRobotEmotion.COMBAT_ALERT;
        state.snapPose();
        final int alarm = RobotGlow.bulbRgb(state);
        assertTrue(
                Math.abs((ARGB.green(idle) + ARGB.green(alarm)) / 2 - ARGB.green(mixed)) <= 1,
                "green halfway between the two moods");
        assertNotEquals(idle, mixed);
        assertNotEquals(alarm, mixed);
    }

    @Test
    void faceDimsWhileSleeping() {
        final RobotRenderState awake = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
        final RobotRenderState asleep = state(EnumRobotEmotion.SLEEPY, 1.0F);
        asleep.sleeping = true;
        asleep.snapPose();
        assertTrue(
                ARGB.alpha(RobotGlow.faceColor(asleep)) < ARGB.alpha(RobotGlow.faceColor(awake)));
        assertEquals(255, ARGB.alpha(RobotGlow.faceColor(awake)));
    }
}
