package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModParticles {
    /** The floating "Z" of a sleeping companion. */
    public static final SimpleParticleType SLEEP_Z =
            Registry.register(
                    BuiltInRegistries.PARTICLE_TYPE,
                    RoboBuddy.id("sleep_z"),
                    new SimpleParticleType(false) {});

    private ModParticles() {}

    public static void initialize() {}
}
