package io.github.brainage04.robobuddy.fabric;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.item.CreativeModeTabs;

public final class RoboBuddyFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RoboBuddy.initialize();
        FabricDefaultAttributeRegistry.register(ModEntities.ROBOT, RobotEntity.createAttributes());
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(
                        output -> {
                            output.accept(ModItems.ROBOT_CORE);
                            output.accept(ModItems.DAMAGED_ROBOT_CORE);
                        });
    }
}
