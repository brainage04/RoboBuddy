package io.github.brainage04.robobuddy.robot;

/**
 * A value that chases a target like a damped spring. It is advanced with the exact solution of the
 * spring equation, so the result depends on elapsed time and never on how often it is updated.
 * Critical damping ({@code zeta >= 1}) settles without overshoot; less damping overshoots and
 * rings.
 */
public final class DampedSpring {
    private final double omega;
    private final double zeta;
    private double position;
    private double velocity;

    /**
     * @param omega natural frequency in radians per tick; the spring settles in about {@code 4 /
     *     omega} ticks
     * @param zeta damping ratio; 1 is critical
     */
    public DampedSpring(final float omega, final float zeta) {
        this.omega = omega;
        this.zeta = zeta;
    }

    public float value() {
        return (float) this.position;
    }

    public void snapTo(final float value) {
        this.position = value;
        this.velocity = 0.0;
    }

    /** Moves {@code ticks} ticks towards {@code target} and returns the new value. */
    public float update(final float target, final float ticks) {
        final double offset = this.position - target;
        if (this.zeta >= 1.0) {
            final double decay = Math.exp(-this.omega * ticks);
            final double drive = this.velocity + this.omega * offset;
            this.position = target + (offset + drive * ticks) * decay;
            this.velocity = (this.velocity - drive * this.omega * ticks) * decay;
        } else {
            final double damped = this.omega * Math.sqrt(1.0 - this.zeta * this.zeta);
            final double decay = Math.exp(-this.zeta * this.omega * ticks);
            final double cos = Math.cos(damped * ticks);
            final double sin = Math.sin(damped * ticks);
            final double sine = (this.velocity + this.zeta * this.omega * offset) / damped;
            final double swing = offset * cos + sine * sin;
            this.position = target + decay * swing;
            this.velocity =
                    decay
                            * (-this.zeta * this.omega * swing
                                    + damped * (sine * cos - offset * sin));
        }
        return this.value();
    }
}
