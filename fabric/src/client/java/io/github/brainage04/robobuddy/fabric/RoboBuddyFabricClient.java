package io.github.brainage04.robobuddy.fabric;

import io.github.brainage04.robobuddy.client.RoboBuddyClient;
import net.fabricmc.api.ClientModInitializer;

public final class RoboBuddyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        RoboBuddyClient.initialize();
    }
}
