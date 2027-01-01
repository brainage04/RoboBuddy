package io.github.brainage04.robobuddy.neoforge;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(RoboBuddy.MOD_ID)
public final class RoboBuddyNeoForge {
    public RoboBuddyNeoForge(final IEventBus modBus) {
        modBus.addListener(RegisterEvent.class, RoboBuddyNeoForge::registerContent);
        modBus.addListener(
                EntityAttributeCreationEvent.class,
                event -> event.put(ModEntities.ROBOT, RobotEntity.createAttributes().build()));
    }

    /**
     * NeoForge opens every registry before its first {@link RegisterEvent} and closes them after
     * the last (26.3.0.119 GameData.unfreezeData and freezeData), so all content goes in at once.
     */
    private static void registerContent(final RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.DATA_COMPONENT_TYPE)) {
            RoboBuddy.initialize();
        }
    }
}
