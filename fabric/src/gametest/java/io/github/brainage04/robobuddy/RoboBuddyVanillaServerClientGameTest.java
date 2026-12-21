package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.VanillaServerClientGameTests;
import io.github.brainage04.robobuddy.client.ServerSupport;
import io.github.brainage04.robobuddy.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.ItemStack;

/**
 * Joins a plain vanilla server, which has no RoboBuddy, and checks that the client stays connected
 * and that none of its items can be taken in creative there, with the conventions' creative-item
 * checks. Runs only under {@code :fabric:runVanillaServerClientGameTest}, which starts that server.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is marked unstable
public final class RoboBuddyVanillaServerClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        VanillaServerClientGameTests.checkCreativeItems(
                context,
                VanillaServerClientGameTests.CreativeItems.of(
                        "RoboBuddy",
                        ServerSupport::serverHasRoboBuddy,
                        ServerSupport::isRoboBuddyItem,
                        () -> new ItemStack(ModItems.ROBOT_CORE)));
    }
}
