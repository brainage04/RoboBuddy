package io.github.brainage04.robobuddy.client.model;

import net.minecraft.util.Mth;

/** A sine wave over ticks: {@code amplitude * sin(rate * t)}. */
public record Wave(float rate, float amplitude) {
    public float at(final float ticks) {
        return Mth.sin(ticks * this.rate) * this.amplitude;
    }

    /** The wave with its negative half mirrored up, for bounces. */
    public float bounce(final float ticks) {
        return Math.abs(Mth.sin(ticks * this.rate)) * this.amplitude;
    }

    public boolean positive(final float ticks) {
        return Mth.sin(ticks * this.rate) > 0.0F;
    }
}
