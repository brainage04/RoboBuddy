package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.block.RobotCoreBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
    private static final float CORE_DESTROY_TIME = 3.0F;
    private static final float CORE_EXPLOSION_RESISTANCE = 6.0F;

    public static final Block ROBOT_CORE =
            Registry.register(
                    BuiltInRegistries.BLOCK,
                    RoboBuddy.id("robot_core"),
                    new RobotCoreBlock(
                            BlockBehaviour.Properties.of()
                                    .setId(
                                            ResourceKey.create(
                                                    Registries.BLOCK, RoboBuddy.id("robot_core")))
                                    .strength(CORE_DESTROY_TIME, CORE_EXPLOSION_RESISTANCE)
                                    .sound(SoundType.METAL)
                                    .noOcclusion()));

    private ModBlocks() {}

    public static void initialize() {}
}
