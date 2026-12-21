package io.github.brainage04.robobuddy.robot;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

/** First-time achievements of a companion, matched by the {@code robobuddy:milestone} trigger. */
public enum EnumRobotMilestone implements StringRepresentable {
    FED,
    DEFENDED,
    FETCHED,
    DYED;

    public static final Codec<EnumRobotMilestone> CODEC =
            StringRepresentable.fromEnum(EnumRobotMilestone::values);

    @Override
    public @NotNull String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
