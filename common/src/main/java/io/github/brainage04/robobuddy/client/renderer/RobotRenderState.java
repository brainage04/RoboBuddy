package io.github.brainage04.robobuddy.client.renderer;

import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import io.github.brainage04.robobuddy.robot.RobotPoseBlend;
import java.util.Arrays;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Everything the companion's model and glow layers need from the entity, copied once per frame. */
public final class RobotRenderState extends ArmedEntityRenderState {
    /** Seconds since the action started, or {@link #NOT_RUNNING}. */
    public static final float NOT_RUNNING = -1.0F;

    private static final EnumRobotEmotion[] EMOTIONS = EnumRobotEmotion.values();
    private static final int ACTION_COUNT = EnumRobotAction.values().length;

    public EnumRobotEmotion emotion = EnumRobotEmotion.IDLE_BLINK;
    public boolean sleeping;
    public boolean sitting;
    public boolean carrying;
    public boolean lowHealth;
    public float healthFraction = 1.0F;

    /** 1 when the companion was just hurt, fading to 0. */
    public float hurt;

    /** The accent colour of the antenna bulb and chest heart, or null when undyed. */
    public @Nullable DyeColor dye;

    /** The posture, carrying and emotion weights the model blends between, 0 to 1. */
    public float sitWeight;

    public float sleepWeight;
    public float carryWeight;

    /** {@link #hurt} after the flinch spring: it overshoots and rings instead of fading. */
    public float flinch;

    public final float[] emotionWeights = new float[EMOTIONS.length];

    /** Spreads the idle animations of several companions apart. */
    public int idlePhase;

    public final float[] actionSeconds = new float[ACTION_COUNT];

    public RobotRenderState() {
        Arrays.fill(this.actionSeconds, NOT_RUNNING);
        this.snapPose();
    }

    /** Copies the smoothed weights of {@code blend}. */
    public void applyBlend(final @NotNull RobotPoseBlend blend) {
        this.sitWeight = blend.sit();
        this.sleepWeight = blend.sleep();
        this.carryWeight = blend.carry();
        this.flinch = blend.flinch();
        for (final EnumRobotEmotion shown : EMOTIONS) {
            this.emotionWeights[shown.ordinal()] = blend.emotion(shown);
        }
    }

    /** Sets every weight straight to the discrete state, with no transition. */
    public void snapPose() {
        this.sitWeight = this.sitting ? 1.0F : 0.0F;
        this.sleepWeight = this.sleeping ? 1.0F : 0.0F;
        this.carryWeight = this.carrying ? 1.0F : 0.0F;
        this.flinch = this.hurt;
        Arrays.fill(this.emotionWeights, 0.0F);
        this.emotionWeights[this.emotion.ordinal()] = 1.0F;
    }

    public float emotionWeight(final @NotNull EnumRobotEmotion shown) {
        return Math.max(0.0F, Math.min(1.0F, this.emotionWeights[shown.ordinal()]));
    }

    public float actionSeconds(final EnumRobotAction action) {
        return this.actionSeconds[action.ordinal()];
    }

    /** Progress 0..1 through {@code action}, or -1 when it is not running. */
    public float actionProgress(final EnumRobotAction action) {
        final float seconds = this.actionSeconds(action);
        if (seconds < 0.0F) {
            return NOT_RUNNING;
        }
        final float progress = seconds / action.durationSeconds();
        return progress >= 1.0F ? NOT_RUNNING : progress;
    }
}
