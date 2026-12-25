package io.github.brainage04.robobuddy;

import io.github.brainage04.robobuddy.item.RobotCoreDispenseBehavior;
import io.github.brainage04.robobuddy.registry.ModBlocks;
import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModParticles;
import io.github.brainage04.robobuddy.registry.ModSounds;
import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.registry.ModTriggers;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.DispenserBlock;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RoboBuddy {
    public static final String MOD_ID = "robobuddy";
    public static final String MOD_NAME = "RoboBuddy";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private RoboBuddy() {}

    public static @NotNull Identifier id(final @NotNull String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    /**
     * Registers content in dependency order: components, sounds, blocks, items, entities, then the
     * statistics and advancement triggers the entity reports to.
     */
    public static void initialize() {
        LOGGER.info("{} initializing...", MOD_NAME);
        ModComponents.initialize();
        ModParticles.initialize();
        ModSounds.initialize();
        ModBlocks.initialize();
        ModItems.initialize();
        ModEntities.initialize();
        ModStats.initialize();
        ModTriggers.initialize();
        DispenserBlock.registerBehavior(ModItems.ROBOT_CORE, new RobotCoreDispenseBehavior());
        LOGGER.info("{} initialized.", MOD_NAME);
    }
}
