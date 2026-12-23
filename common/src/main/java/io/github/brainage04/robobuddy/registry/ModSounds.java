package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import org.jetbrains.annotations.NotNull;

/**
 * The companion's own sound events. {@code assets/robobuddy/sounds.json} maps each one to a vanilla
 * sound with its own pitch and its own subtitle, so no vanilla subtitle ever names another mob.
 */
public final class ModSounds {
    public static final SoundEvent AWAKEN = register("entity.robot.awaken");
    public static final SoundEvent POWER_UP = register("entity.robot.power_up");
    public static final SoundEvent STEP = register("entity.robot.step");
    public static final SoundEvent PICK_UP = register("entity.robot.pick_up");
    public static final SoundEvent DELIVER = register("entity.robot.deliver");
    public static final SoundEvent WHIMPER = register("entity.robot.whimper");
    public static final SoundEvent SHUT_DOWN = register("entity.robot.shut_down");
    public static final SoundEvent MUNCH = register("entity.robot.munch");
    public static final SoundEvent CHIME = register("entity.robot.chime");

    private ModSounds() {}

    private static @NotNull SoundEvent register(final @NotNull String path) {
        final Identifier id = RoboBuddy.id(path);
        return Registry.register(
                BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void initialize() {}
}
