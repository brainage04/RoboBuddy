package io.github.brainage04.robobuddy.fabric;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

public final class RoboBuddyFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RoboBuddy.initialize();
        FabricDefaultAttributeRegistry.register(ModEntities.ROBOT, RobotEntity.createAttributes());
    }
}
