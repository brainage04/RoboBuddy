package io.github.brainage04.robobuddy.client.renderer;

import io.github.brainage04.robobuddy.robot.RobotAction;
import io.github.brainage04.robobuddy.robot.RobotEmotion;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;

/** Everything the companion's model and glow layers need from the entity, copied once per frame. */
public final class RobotRenderState extends ArmedEntityRenderState {
    /** Seconds since the action started, or {@link #NOT_RUNNING}. */
    public static final float NOT_RUNNING = -1.0F;

    public RobotEmotion emotion = RobotEmotion.IDLE_BLINK;
    public boolean sleeping;
    public boolean sitting;
    public boolean carrying;
    public boolean lowHealth;
    public float healthFraction = 1.0F;

    /** 1 when the companion was just hurt, fading to 0. */
    public float hurt;

    /** Spreads the idle animations of several companions apart. */
    public int idlePhase;

    public final float[] actionSeconds = new float[RobotAction.values().length];

    public float actionSeconds(final RobotAction action) {
        return this.actionSeconds[action.ordinal()];
    }

    /** Progress 0..1 through {@code action}, or -1 when it is not running. */
    public float actionProgress(final RobotAction action) {
        final float seconds = this.actionSeconds(action);
        if (seconds < 0.0F) {
            return NOT_RUNNING;
        }
        final float progress = seconds / action.durationSeconds();
        return progress >= 1.0F ? NOT_RUNNING : progress;
    }
}
