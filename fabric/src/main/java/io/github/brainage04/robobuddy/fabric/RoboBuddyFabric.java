package io.github.brainage04.robobuddy.fabric;

import io.github.brainage04.robobuddy.RoboBuddy;
import net.fabricmc.api.ModInitializer;

public final class RoboBuddyFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RoboBuddy.initialize();
    }
}
