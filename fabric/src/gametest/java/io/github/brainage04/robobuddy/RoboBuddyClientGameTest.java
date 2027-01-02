package io.github.brainage04.robobuddy;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Runs the showcase film, which checks everything it shows. */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class RoboBuddyClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        if (!JourneyComparison.isRequested() && !JourneyTerrainBenchmark.isRequested()) {
            RoboBuddyShowcase.run(context);
        }
    }
}
