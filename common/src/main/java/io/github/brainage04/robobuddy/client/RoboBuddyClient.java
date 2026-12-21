package io.github.brainage04.robobuddy.client;

import io.github.brainage04.robobuddy.RoboBuddy;

public final class RoboBuddyClient {
    private static volatile boolean initialized;

    private RoboBuddyClient() {}

    public static void initialize() {
        initialized = true;
        RoboBuddy.LOGGER.info("{} client initialised.", RoboBuddy.MOD_NAME);
    }

    public static boolean isInitialized() {
        return initialized;
    }
}
