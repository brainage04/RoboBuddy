package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.robobuddy.client.RoboBuddyClient;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

@SuppressWarnings("UnstableApiUsage")
public class RoboBuddyClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(final ClientGameTestContext context) {
        final Properties serverProperties = ClientGameTestServers.flatServerProperties();

        ClientGameTestServers.withDedicatedServer(
                context,
                serverProperties,
                "RoboBuddy GameTest",
                server -> {
                    context.computeOnClient(
                            client -> {
                                if (!RoboBuddyClient.isInitialized()) {
                                    throw new AssertionError(
                                            "Expected the client initializer to run before the client GameTest.");
                                }

                                if (client.level == null) {
                                    throw new AssertionError(
                                            "Expected the client to be connected to a world during the client GameTest.");
                                }

                                if (client.player == null) {
                                    throw new AssertionError(
                                            "Expected the client player to be available during the client GameTest.");
                                }

                                return null;
                            });

                    ClientGameTestRecorder.startRecording(context);
                    ClientGameTestRecorder.showStep(
                            context,
                            "template.ready",
                            "Template client GameTest",
                            "client initializer and world ready");
                    context.waitTicks(20);
                });
    }
}
