package io.github.brainage04.robobuddy;

import io.github.brainage04.robobuddy.registry.ModBlocks;
import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModItems;
import io.github.brainage04.robobuddy.registry.ModParticles;
import net.minecraft.resources.Identifier;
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

    /** Registers content in dependency order: components, blocks, items, then entities. */
    public static void initialize() {
        LOGGER.info("{} initialising...", MOD_NAME);
        ModComponents.initialize();
        ModParticles.initialize();
        ModBlocks.initialize();
        ModItems.initialize();
        ModEntities.initialize();
        LOGGER.info("{} initialised.", MOD_NAME);
    }
}
