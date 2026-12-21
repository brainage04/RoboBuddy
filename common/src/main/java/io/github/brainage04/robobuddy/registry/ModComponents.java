package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.robot.RobotMode;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

public final class ModComponents {
    /** The mode a companion had when it was disassembled, restored when its core is used again. */
    public static final DataComponentType<RobotMode> ROBOT_MODE =
            Registry.register(
                    BuiltInRegistries.DATA_COMPONENT_TYPE,
                    RoboBuddy.id("robot_mode"),
                    DataComponentType.<RobotMode>builder()
                            .persistent(RobotMode.CODEC)
                            .networkSynchronized(
                                    ByteBufCodecs.idMapper(RobotMode::byId, RobotMode::ordinal))
                            .build());

    private ModComponents() {}

    public static void initialize() {}
}
