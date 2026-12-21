package io.github.brainage04.robobuddy;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import org.junit.jupiter.api.Test;

class RoboBuddyMetadataTest {
    @Test
    void fabricLoaderBootsInServerModeForTests() {
        assertEquals(EnvType.SERVER, FabricLoader.getInstance().getEnvironmentType());
    }

    @Test
    void fabricLoaderCanResolveTheTemplateModMetadata() {
        final ModContainer mod =
                FabricLoader.getInstance()
                        .getModContainer(RoboBuddy.MOD_ID)
                        .orElseThrow(
                                () ->
                                        new AssertionError(
                                                "Expected the template mod to be loaded for tests."));
        final ModMetadata metadata = mod.getMetadata();

        assertAll(
                () -> assertEquals(RoboBuddy.MOD_ID, metadata.getId()),
                () -> assertEquals(RoboBuddy.MOD_NAME, metadata.getName()),
                () -> assertTrue(metadata.getLicense().contains("MIT")),
                () -> assertTrue(mod.findPath("fabric.mod.json").isPresent()));
    }
}
