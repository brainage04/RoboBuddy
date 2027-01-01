package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.DyeColor;

public final class ModComponents {
    /** The mode a companion had when it was disassembled, restored when its core is used again. */
    public static final DataComponentType<EnumRobotMode> ROBOT_MODE =
            Registry.register(
                    BuiltInRegistries.DATA_COMPONENT_TYPE,
                    RoboBuddy.id("robot_mode"),
                    DataComponentType.<EnumRobotMode>builder()
                            .persistent(EnumRobotMode.CODEC)
                            .networkSynchronized(
                                    ByteBufCodecs.idMapper(
                                            EnumRobotMode::byId, EnumRobotMode::ordinal))
                            .build());

    /** The accent colour a companion had when it was disassembled, restored with its core. */
    public static final DataComponentType<DyeColor> ROBOT_DYE =
            Registry.register(
                    BuiltInRegistries.DATA_COMPONENT_TYPE,
                    RoboBuddy.id("robot_dye"),
                    DataComponentType.<DyeColor>builder()
                            .persistent(DyeColor.CODEC)
                            .networkSynchronized(DyeColor.STREAM_CODEC)
                            .build());

    private ModComponents() {}

    public static void initialize() {}
}
