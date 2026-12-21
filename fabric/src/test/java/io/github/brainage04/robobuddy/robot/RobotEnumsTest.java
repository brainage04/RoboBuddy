package io.github.brainage04.robobuddy.robot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RobotEnumsTest {
    @Test
    void modesCycleFollowStayWork() {
        assertEquals(EnumRobotMode.STAY, EnumRobotMode.FOLLOW.next());
        assertEquals(EnumRobotMode.WORK, EnumRobotMode.STAY.next());
        assertEquals(EnumRobotMode.FOLLOW, EnumRobotMode.WORK.next());
    }

    @Test
    void modeByIdWrapsAndRoundTripsThroughItsCodec() {
        assertEquals(EnumRobotMode.FOLLOW, EnumRobotMode.byId(EnumRobotMode.values().length));
        for (final EnumRobotMode mode : EnumRobotMode.values()) {
            final var encoded =
                    EnumRobotMode.CODEC.encodeStart(JsonOps.INSTANCE, mode).getOrThrow();
            assertEquals(new JsonPrimitive(mode.getSerializedName()), encoded);
            assertEquals(mode, EnumRobotMode.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        }
    }

    @Test
    void actionEventsAreUniqueAndResolveBack() {
        final Set<Byte> seen = new HashSet<>();
        for (final EnumRobotAction action : EnumRobotAction.values()) {
            assertTrue(seen.add(action.eventId()), "duplicate event id for " + action);
            assertEquals(action, EnumRobotAction.byEvent(action.eventId()));
            assertTrue(action.durationSeconds() > 0.0F);
        }
        assertNull(EnumRobotAction.byEvent((byte) 0));
    }

    @Test
    void everyEmotionHasItsOwnTexturePart() {
        final Set<String> parts = new HashSet<>();
        for (final EnumRobotEmotion emotion : EnumRobotEmotion.values()) {
            assertTrue(parts.add(emotion.texturePart()));
        }
    }
}
