package io.github.brainage04.robobuddy.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.robobuddy.client.model.RobotModel;
import io.github.brainage04.robobuddy.robot.EnumRobotEmotion;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The emissive texture must carry what the model's face, heart and bulb parts point at. */
class RobotAssetsTest {
    private static final int FACE_WIDTH = 9;
    private static final int FACE_HEIGHT = 6;
    private static final int HEART_WIDTH = 7;
    private static final int HEART_HEIGHT = 6;
    private static final int[] HEART_CELL = {0, 0};
    private static final int[] HEART_LOW_CELL = {8, 0};
    private static final int[] DYED_HEART_CELL = {16, 0};
    private static final int[] DYED_HEART_LOW_CELL = {24, 0};
    private static final int[] DYED_HEART_SHINE_CELL = {32, 0};
    private static final int[] BULB_FACE_NORTH = {4, 49};
    private static final int BULB_FACE_SIZE = 4;

    private static BufferedImage load(final String path) throws IOException {
        try (InputStream in =
                RobotAssetsTest.class.getResourceAsStream("/assets/robobuddy/textures/" + path)) {
            assertTrue(in != null, path + " must be packaged");
            return ImageIO.read(in);
        }
    }

    private static int lit(
            final BufferedImage image, final int x0, final int y0, final int w, final int h) {
        int count = 0;
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    count++;
                }
            }
        }
        return count;
    }

    private static String signature(final BufferedImage image, final int x0, final int y0) {
        final StringBuilder out = new StringBuilder();
        for (int y = y0; y < y0 + FACE_HEIGHT; y++) {
            for (int x = x0; x < x0 + FACE_WIDTH; x++) {
                out.append(Integer.toHexString(image.getRGB(x, y))).append(',');
            }
        }
        return out.toString();
    }

    @Test
    void entityTexturesMatchTheModelSize() throws IOException {
        for (final String name : new String[] {"entity/robot.png", "entity/robot_glow.png"}) {
            final BufferedImage image = load(name);
            assertEquals(RobotModel.TEXTURE_SIZE, image.getWidth(), name);
            assertEquals(RobotModel.TEXTURE_SIZE, image.getHeight(), name);
        }
    }

    @Test
    void everyEmotionHasItsOwnLitFaceCell() throws IOException {
        final BufferedImage glow = load("entity/robot_glow.png");
        final Map<String, int[]> cells = RobotModel.faceCells();
        assertEquals(
                EnumRobotEmotion.values().length + 1,
                cells.size(),
                "one cell per emotion plus the blink frame");
        final List<String> signatures = new ArrayList<>();
        for (final Map.Entry<String, int[]> cell : cells.entrySet()) {
            final int[] at = cell.getValue();
            assertTrue(
                    lit(glow, at[0], at[1], FACE_WIDTH, FACE_HEIGHT) >= FACE_WIDTH,
                    cell.getKey() + " face has no pixels");
            final String signature = signature(glow, at[0], at[1]);
            assertFalse(signatures.contains(signature), cell.getKey() + " repeats another face");
            signatures.add(signature);
        }
    }

    @Test
    void heartAndBulbAreLit() throws IOException {
        final BufferedImage glow = load("entity/robot_glow.png");
        assertTrue(
                lit(glow, HEART_CELL[0], HEART_CELL[1], HEART_WIDTH, HEART_HEIGHT) > HEART_WIDTH);
        assertTrue(lit(glow, HEART_LOW_CELL[0], HEART_LOW_CELL[1], HEART_WIDTH, HEART_HEIGHT) > 0);
        assertEquals(
                BULB_FACE_SIZE * BULB_FACE_SIZE,
                lit(glow, BULB_FACE_NORTH[0], BULB_FACE_NORTH[1], BULB_FACE_SIZE, BULB_FACE_SIZE));
    }

    @Test
    void dyedHeartHasTheShapeOfTheUndyedOne() throws IOException {
        final BufferedImage glow = load("entity/robot_glow.png");
        assertEquals(
                1,
                lit(
                        glow,
                        DYED_HEART_SHINE_CELL[0],
                        DYED_HEART_SHINE_CELL[1],
                        HEART_WIDTH,
                        HEART_HEIGHT));
        for (int y = 0; y < HEART_HEIGHT; y++) {
            for (int x = 0; x < HEART_WIDTH; x++) {
                assertEquals(
                        lit(glow, HEART_CELL[0] + x, HEART_CELL[1] + y, 1, 1),
                        lit(glow, DYED_HEART_CELL[0] + x, DYED_HEART_CELL[1] + y, 1, 1)
                                + lit(
                                        glow,
                                        DYED_HEART_SHINE_CELL[0] + x,
                                        DYED_HEART_SHINE_CELL[1] + y,
                                        1,
                                        1));
                assertEquals(
                        lit(glow, HEART_LOW_CELL[0] + x, HEART_LOW_CELL[1] + y, 1, 1),
                        lit(glow, DYED_HEART_LOW_CELL[0] + x, DYED_HEART_LOW_CELL[1] + y, 1, 1));
            }
        }
    }

    @Test
    void faceCellsDoNotOverlapTheHeartCells() {
        for (final int[] cell : RobotModel.faceCells().values()) {
            assertTrue(cell[1] >= HEART_HEIGHT, "a face cell sits on the heart cells");
        }
    }
}
