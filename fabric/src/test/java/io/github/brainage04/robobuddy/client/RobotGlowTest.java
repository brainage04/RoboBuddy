package io.github.brainage04.robobuddy.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.robobuddy.client.renderer.RobotGlow;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderState;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

class RobotGlowTest {
    private static final int SAMPLE_TICKS = 400;

    private static RobotRenderState state(final EnumRobotEmotion emotion, final float health) {
        final RobotRenderState state = new RobotRenderState();
        state.emotion = emotion;
        state.healthFraction = health;
        state.lowHealth = health <= 0.3F;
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
    void faceDimsWhileSleeping() {
        final RobotRenderState awake = state(EnumRobotEmotion.IDLE_BLINK, 1.0F);
        final RobotRenderState asleep = state(EnumRobotEmotion.SLEEPY, 1.0F);
        asleep.sleeping = true;
        assertTrue(
                ARGB.alpha(RobotGlow.faceColor(asleep)) < ARGB.alpha(RobotGlow.faceColor(awake)));
        assertEquals(255, ARGB.alpha(RobotGlow.faceColor(awake)));
    }
}
