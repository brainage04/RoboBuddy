package io.github.brainage04.robobuddy.registry;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    private static final float ROBOT_WIDTH = 0.6F;
    private static final float ROBOT_HEIGHT = 1.45F;
    private static final float ROBOT_EYE_HEIGHT = 1.2F;
    private static final int ROBOT_TRACKING_RANGE = 10;

    public static final EntityType<RobotEntity> ROBOT =
            Registry.register(
                    BuiltInRegistries.ENTITY_TYPE,
                    RoboBuddy.id("robot"),
                    EntityType.Builder.of(RobotEntity::new, MobCategory.CREATURE)
                            .sized(ROBOT_WIDTH, ROBOT_HEIGHT)
                            .eyeHeight(ROBOT_EYE_HEIGHT)
                            .clientTrackingRange(ROBOT_TRACKING_RANGE)
                            .build(
                                    ResourceKey.create(
                                            Registries.ENTITY_TYPE, RoboBuddy.id("robot"))));

    private ModEntities() {}

    public static void initialize() {}
}
