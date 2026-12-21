package io.github.brainage04.robobuddy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RoboBuddy {
    public static final String MOD_ID = "robobuddy";
    public static final String MOD_NAME = "RoboBuddy";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private RoboBuddy() {}

    public static void initialize() {
        LOGGER.info("{} initialised.", MOD_NAME);
    }
}
