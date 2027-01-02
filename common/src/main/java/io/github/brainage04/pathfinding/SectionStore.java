package io.github.brainage04.pathfinding;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * BlockCodes of every loaded chunk, in world coordinates. The thread that owns the world writes it
 * and copies windows from it; searches only ever see such copies. Chunks that are not loaded, and
 * everything outside the build height, read as unknown, never as air.
 */
public final class SectionStore {
    private static final int SIDE = 16, LAYER = SIDE * SIDE, VOLUME = LAYER * SIDE, LOG = 1 << 12;

    /** In place of a height: the whole chunk at these chunk coordinates came or went. */
    private static final int WHOLE = Integer.MIN_VALUE;

    private final int minSection, sections;
    // A section is either all its codes or the single code it consists of.
    private final Map<Long, byte[][]> chunks = new HashMap<>();
    // Positions changed since each version, as a ring. A reader that falls behind recopies.
    private final int[] logX = new int[LOG], logY = new int[LOG], logZ = new int[LOG];
    private long version;

    public SectionStore(int minSection, int sections) {
        this.minSection = minSection;
        this.sections = sections;
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    public boolean loaded(int chunkX, int chunkZ) {
        return chunks.containsKey(key(chunkX, chunkZ));
    }

    /**
     * Sections bottom to top, each 4096 codes ordered x, then z, then y, or one code for all of it.
     */
    public void load(int chunkX, int chunkZ, byte[][] codes) {
        if (codes.length != sections)
            throw new IllegalArgumentException("Expected " + sections + " sections");
        for (byte[] section : codes) check(section);
        chunks.put(key(chunkX, chunkZ), codes.clone());
        log(chunkX, WHOLE, chunkZ);
    }

    public void unload(int chunkX, int chunkZ) {
        if (chunks.remove(key(chunkX, chunkZ)) != null) log(chunkX, WHOLE, chunkZ);
    }

    private static void check(byte[] section) {
        if (section.length != 1 && section.length != VOLUME)
            throw new IllegalArgumentException("Bad section length");
    }

    /** Compare a section with its current contents and record each difference. */
    public void update(int chunkX, int section, int chunkZ, byte[] codes) {
        check(codes);
        byte[][] chunk = chunks.get(key(chunkX, chunkZ));
        if (chunk == null) throw new IllegalStateException("Chunk is not loaded");
        byte[] old = chunk[section - minSection];
        if (Arrays.equals(old, codes)) return;
        for (int i = 0; i < VOLUME; i++) {
            if (old[old.length == 1 ? 0 : i] != codes[codes.length == 1 ? 0 : i]) {
                log(
                        chunkX * SIDE + i % SIDE,
                        section * SIDE + i / LAYER,
                        chunkZ * SIDE + i / SIDE % SIDE);
            }
        }
        chunk[section - minSection] = codes;
    }

    public void set(int x, int y, int z, byte code) {
        byte[][] chunk = chunks.get(key(x >> 4, z >> 4));
        int section = (y >> 4) - minSection;
        if (chunk == null || section < 0 || section >= sections || code(x, y, z) == (code & 0xFF))
            return;
        byte[] codes = chunk[section];
        codes = codes.length == 1 ? filled(codes[0]) : codes.clone();
        codes[x & 15 | (z & 15) << 4 | (y & 15) << 8] = code;
        chunk[section] = codes;
        log(x, y, z);
    }

    private static byte[] filled(byte code) {
        byte[] codes = new byte[VOLUME];
        Arrays.fill(codes, code);
        return codes;
    }

    private void log(int x, int y, int z) {
        int i = (int) (version++ & LOG - 1);
        logX[i] = x;
        logY[i] = y;
        logZ[i] = z;
    }

    public int code(int x, int y, int z) {
        byte[][] chunk = chunks.get(key(x >> 4, z >> 4));
        int section = (y >> 4) - minSection;
        if (chunk == null || section < 0 || section >= sections) return BlockCodes.UNKNOWN;
        byte[] codes = chunk[section];
        return codes[codes.length == 1 ? 0 : x & 15 | (z & 15) << 4 | (y & 15) << 8] & 0xFF;
    }

    int bottom() {
        return minSection * SIDE;
    }

    int top() {
        return (minSection + sections) * SIDE;
    }

    /** A movable box of cells in planner order, kept up to date with the store. */
    final class Window {
        final int width, height, depth, layer;

        /**
         * Replaced rather than modified by a refresh while shared, so searches can keep reading it.
         */
        byte[] cells;

        /** Columns whose neighbourhood leaves the window or the loaded chunks. */
        final boolean[] frontier;

        /** Whether every column is loaded. */
        boolean complete;

        int x, y, z;
        private final boolean[] known;
        private long seen = -1;

        Window(int width, int height, int depth) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            layer = width * depth;
            frontier = new boolean[layer];
            known = new boolean[layer];
        }

        /** Put the corner here and copy everything. */
        void place(int newX, int newY, int newZ) {
            x = newX;
            y = newY;
            z = newZ;
            copy();
        }

        /**
         * Returns whether any cell differs from before. shared: somebody still reads the old cells.
         */
        boolean refresh(boolean shared) {
            if (seen == version) return false;
            if (version - seen > LOG) {
                byte[] before = cells;
                copy();
                return !Arrays.equals(before, cells);
            }
            byte[] next = null;
            boolean chunks = false;
            for (; seen < version; seen++) {
                int i = (int) (seen & LOG - 1);
                if (logY[i] == WHOLE) {
                    int x0 = logX[i] << 4, z0 = logZ[i] << 4;
                    if (x0 + SIDE <= x || z0 + SIDE <= z || x0 >= x + width || z0 >= z + depth)
                        continue;
                    if (next == null) next = shared ? cells.clone() : cells;
                    copy(next, logX[i], logZ[i]);
                    chunks = true;
                    continue;
                }
                int cell = cell(logX[i], logY[i], logZ[i]);
                if (cell < 0) continue;
                byte code = (byte) code(logX[i], logY[i], logZ[i]);
                if (next == null) {
                    if (cells[cell] == code) continue;
                    next = shared ? cells.clone() : cells;
                }
                next[cell] = code;
            }
            if (next == null) return false;
            cells = next;
            if (chunks) survey();
            return true;
        }

        int cell(int wx, int wy, int wz) {
            int i = wx - x, j = wy - y, k = wz - z;
            return i < 0 || j < 0 || k < 0 || i >= width || j >= height || k >= depth
                    ? -1
                    : i + width * k + layer * j;
        }

        long version() {
            return version;
        }

        private void copy() {
            seen = version;
            cells = new byte[layer * height];
            for (int cz = z >> 4; cz << 4 < z + depth; cz++) {
                for (int cx = x >> 4; cx << 4 < x + width; cx++) copy(cells, cx, cz);
            }
            survey();
        }

        // The part of one chunk that lies in the window.
        private void copy(byte[] to, int cx, int cz) {
            byte[][] chunk = chunks.get(key(cx, cz));
            int x0 = Math.max(x, cx << 4), x1 = Math.min(x + width, cx + 1 << 4);
            int z0 = Math.max(z, cz << 4), z1 = Math.min(z + depth, cz + 1 << 4);
            for (int wz = z0; wz < z1; wz++) {
                int row = (wz - z) * width + x0 - x;
                Arrays.fill(known, row, row + x1 - x0, chunk != null);
                for (int wy = y; wy < y + height; wy++) {
                    byte[] codes =
                            chunk == null || wy < bottom() || wy >= top()
                                    ? null
                                    : chunk[(wy >> 4) - minSection];
                    int at = (wy - y) * layer + row;
                    if (codes == null || codes.length == 1) {
                        Arrays.fill(
                                to,
                                at,
                                at + x1 - x0,
                                codes == null ? (byte) BlockCodes.UNKNOWN : codes[0]);
                    } else {
                        System.arraycopy(
                                codes, x0 & 15 | (wz & 15) << 4 | (wy & 15) << 8, to, at, x1 - x0);
                    }
                }
            }
        }

        private void survey() {
            complete = true;
            for (boolean column : known) complete &= column;
            // One cell of slack: the body of an actor at the edge overlaps the neighbouring column.
            for (int k = 0; k < depth; k++) {
                for (int i = 0; i < width; i++) {
                    boolean edge = i < 2 || k < 2 || i >= width - 2 || k >= depth - 2;
                    frontier[i + width * k] =
                            edge
                                    || !known[i - 1 + width * k]
                                    || !known[i + 1 + width * k]
                                    || !known[i + width * (k - 1)]
                                    || !known[i + width * (k + 1)];
                }
            }
        }
    }
}
