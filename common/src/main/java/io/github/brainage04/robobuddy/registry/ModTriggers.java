package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.advancement.RobotMilestoneTrigger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModTriggers {
    public static final RobotMilestoneTrigger MILESTONE =
            Registry.register(
                    BuiltInRegistries.TRIGGER_TYPES,
                    RoboBuddy.id("milestone"),
                    new RobotMilestoneTrigger());

    private ModTriggers() {}

    public static void initialize() {}
}
