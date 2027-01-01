package io.github.brainage04.robobuddy.robot;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/** What a companion does when nobody gives it an order: follow its owner, power down, or work. */
public enum EnumRobotMode implements StringRepresentable {
    FOLLOW,
    STAY,
    WORK;

    public static final Codec<EnumRobotMode> CODEC =
            StringRepresentable.fromEnum(EnumRobotMode::values);
    private static final EnumRobotMode[] VALUES = values();

    public static @NotNull EnumRobotMode byId(final int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    public @NotNull EnumRobotMode next() {
        return byId(this.ordinal() + 1);
    }

    public @NotNull Component label() {
        return Component.translatable("robobuddy.mode." + this.getSerializedName());
    }

    @Override
    public @NotNull String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
