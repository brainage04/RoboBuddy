package io.github.brainage04.pathfinding;

/**
 * One-byte block encoding shared by planner, predictor and adapters: collision boxes, and their
 * occupancy in sixteenths of a block for the planner. Directions are N, E, S, W = 0-3. Codes 0-44
 * are also produced by playlab/benchmark/run.py and must not move.
 */
final class BlockCodes {
    static final int AIR = 0, CUBE = 1, UNKNOWN = 2, FIXED = 3;
    static final int SLIME = 4, ICE = 5, BLUE_ICE = 6;

    /** Ladders and plates lie against the face opposite their direction. */
    static final int LADDER = 7, TRAPDOOR = 11;

    /** Straight stairs, tall side toward their direction. */
    static final int BOTTOM_STAIR = 15, TOP_STAIR = 19;

    static final int BOTTOM_SLAB = 23, TOP_SLAB = 24;

    /** Closed trapdoors that cannot be opened by hand. */
    static final int LOW_HATCH = 25, HIGH_HATCH = 26;

    static final int FARMLAND = 27, CARPET = 28;

    /** Plus a mask of connected sides. */
    static final int PANE = 29;

    /** A water source, including plants that stand in one. */
    static final int WATER = PANE + 16;

    /** Openable by hand, either half: plus 4 * facing + 2 * hinge on the right + open. */
    static final int DOOR = 46;

    /** A door that needs redstone: plus the direction its shape faces. */
    static final int PLATE = DOOR + 16;

    /** Plus 2 * (facing east or west) + open. */
    static final int GATE = PLATE + 4;

    /** Plus a mask of connected sides. */
    static final int FENCE = GATE + 4;

    /** Corner stairs: plus 8 * upside down + (0-3 outer, 4-7 inner) by corner NW, NE, SW, SE. */
    static final int CORNER = FENCE + 16;

    /** Openable trapdoors: plus 4 * facing + 2 * top half + open. */
    static final int HATCH = CORNER + 16;

    static final int SOUL_SAND = HATCH + 16, HONEY = SOUL_SAND + 1, POWDER_SNOW = HONEY + 1;

    /** Source lava, and lava whose flow is not modeled. Neither is ever entered on purpose. */
    static final int LAVA = POWDER_SNOW + 1, LAVA_FLOW = LAVA + 1;

    /** A full cube that burns whoever stands on it, and fire, which has no collision. */
    static final int MAGMA = LAVA_FLOW + 1, FIRE = MAGMA + 1;

    /** Flowing water: plus its amount, 1-7 eighths. WATER_FALL is the falling kind. */
    static final int WATER_FLOW = FIRE, WATER_FALL = WATER_FLOW + 8;

    static final int COUNT = WATER_FALL + 1;

    record Box(double x0, double y0, double z0, double x1, double y1, double z1) {}

    private static final Box[] CUBE_SHAPE = {new Box(0, 0, 0, 1, 1, 1)};
    static final Box[][] SHAPES = new Box[COUNT][];

    /**
     * Regions swept by a 0.6-wide actor walking through the middle of a cell: SPAN + side runs from
     * the centre stance to that side, LIP + side is the half touching it. CENTER is the stance
     * alone and WHOLE the entire cell.
     */
    static final int SPAN = 0, LIP = 4, CENTER = 8, WHOLE = 9;

    private static final int FULL = 0xFFFF;

    /** Occupied sixteenths, lowest first, by region and code. Unknown cells and water are full. */
    private static final int[][] LAYERS = new int[WHOLE + 1][COUNT];

    private static final double NEAR = 0.2, FAR = 0.8;

    private BlockCodes() {}

    static {
        SHAPES[AIR] =
                SHAPES[WATER] = SHAPES[UNKNOWN] = new Box[0]; // callers test for UNKNOWN first
        SHAPES[CUBE] = SHAPES[FIXED] = SHAPES[SLIME] = SHAPES[ICE] = SHAPES[BLUE_ICE] = CUBE_SHAPE;
        for (int i = 0; i < 4; i++) {
            Box plate = face((i + 2) % 4, 3.0 / 16, 0, 1);
            SHAPES[LADDER + i] = SHAPES[TRAPDOOR + i] = SHAPES[PLATE + i] = new Box[] {plate};
            SHAPES[BOTTOM_STAIR + i] = new Box[] {new Box(0, 0, 0, 1, .5, 1), face(i, .5, .5, 1)};
            SHAPES[TOP_STAIR + i] = new Box[] {new Box(0, .5, 0, 1, 1, 1), face(i, .5, 0, .5)};
        }
        SHAPES[BOTTOM_SLAB] = layer(0, .5);
        SHAPES[TOP_SLAB] = layer(.5, 1);
        SHAPES[LOW_HATCH] = layer(0, 3.0 / 16);
        SHAPES[HIGH_HATCH] = layer(13.0 / 16, 1);
        SHAPES[FARMLAND] = layer(0, 15.0 / 16);
        SHAPES[CARPET] = layer(0, 1.0 / 16);
        SHAPES[SOUL_SAND] = layer(0, 14.0 / 16);
        SHAPES[HONEY] = new Box[] {new Box(1.0 / 16, 0, 1.0 / 16, 15.0 / 16, 15.0 / 16, 15.0 / 16)};
        SHAPES[MAGMA] = CUBE_SHAPE;
        for (int code = POWDER_SNOW; code < COUNT; code++)
            if (code != MAGMA) SHAPES[code] = SHAPES[AIR];
        for (int mask = 0; mask < 16; mask++) {
            SHAPES[PANE + mask] = cross(mask, 7.0 / 16, 1);
            SHAPES[FENCE + mask] = cross(mask, 6.0 / 16, 1.5);
        }
        for (int i = 0; i < 16; i++) {
            int facing = i / 4;
            boolean open = (i & 1) != 0, second = (i & 2) != 0;
            SHAPES[DOOR + i] = SHAPES[PLATE + (open ? facing + (second ? 3 : 1) : facing) % 4];
            SHAPES[HATCH + i] =
                    open ? SHAPES[PLATE + facing] : SHAPES[second ? HIGH_HATCH : LOW_HATCH];
        }
        SHAPES[GATE] = new Box[] {new Box(0, 0, 6.0 / 16, 1, 1.5, 10.0 / 16)};
        SHAPES[GATE + 2] = new Box[] {new Box(6.0 / 16, 0, 0, 10.0 / 16, 1.5, 1)};
        SHAPES[GATE + 1] = SHAPES[GATE + 3] = SHAPES[AIR];
        for (int i = 0; i < 16; i++) {
            boolean top = i >= 8, inner = (i & 4) != 0;
            double low = top ? 0 : .5;
            Box slab = new Box(0, top ? .5 : 0, 0, 1, top ? 1 : .5, 1);
            // An inner corner lacks only the quarter opposite the named one.
            int corner = i & 3;
            SHAPES[CORNER + i] =
                    inner
                            ? new Box[] {
                                slab,
                                quarter(corner, low),
                                quarter(corner ^ 1, low),
                                quarter(corner ^ 2, low)
                            }
                            : new Box[] {slab, quarter(corner, low)};
        }
        for (int code = 0; code < COUNT; code++) {
            for (int side = 0; side < 4; side++) {
                LAYERS[SPAN + side][code] = occupied(code, side, FAR);
                LAYERS[LIP + side][code] = occupied(code, side, .5);
            }
            LAYERS[CENTER][code] = occupied(code, NEAR, NEAR, FAR, FAR);
            LAYERS[WHOLE][code] = occupied(code, 0, 0, 1, 1);
        }
    }

    private static Box[] layer(double y0, double y1) {
        return new Box[] {new Box(0, y0, 0, 1, y1, 1)};
    }

    private static Box quarter(int corner, double y0) {
        double x = (corner & 1) * .5, z = (corner >> 1) * .5;
        return new Box(x, y0, z, x + .5, y0 + .5, z + .5);
    }

    private static Box face(int side, double t, double y0, double y1) {
        return switch (side) {
            case 0 -> new Box(0, y0, 0, 1, y1, t);
            case 1 -> new Box(1 - t, y0, 0, 1, y1, 1);
            case 2 -> new Box(0, y0, 1 - t, 1, y1, 1);
            default -> new Box(0, y0, 0, t, y1, 1);
        };
    }

    private static Box[] cross(int mask, double lo, double top) {
        double hi = 1 - lo;
        Box[] arms = {
            new Box(lo, 0, 0, hi, top, lo),
            new Box(hi, 0, lo, 1, top, hi),
            new Box(lo, 0, hi, hi, top, 1),
            new Box(0, 0, lo, lo, top, hi)
        };
        Box[] parts = new Box[1 + Integer.bitCount(mask)];
        parts[0] = new Box(lo, 0, lo, hi, top, hi);
        int next = 1;
        for (int i = 0; i < arms.length; i++) if ((mask & (1 << i)) != 0) parts[next++] = arms[i];
        return parts;
    }

    // Movement may pass through these, but planning treats them as occupied unless it asks for
    // them.
    private static boolean avoided(int code) {
        return code == UNKNOWN
                || water(code)
                || code >= POWDER_SNOW && code <= LAVA_FLOW
                || code == FIRE;
    }

    private static int occupied(int code, int side, double reach) {
        return switch (side) {
            case 0 -> occupied(code, NEAR, 0, FAR, reach);
            case 1 -> occupied(code, 1 - reach, NEAR, 1, FAR);
            case 2 -> occupied(code, NEAR, 1 - reach, FAR, 1);
            default -> occupied(code, 0, NEAR, reach, FAR);
        };
    }

    private static int occupied(int code, double x0, double z0, double x1, double z1) {
        if (avoided(code)) return FULL;
        int layers = 0;
        for (Box b : SHAPES[code]) {
            if (b.x0 >= x1 || b.x1 <= x0 || b.z0 >= z1 || b.z1 <= z0) continue;
            for (int y = (int) (b.y0 * 16); y < Math.min(16, b.y1 * 16); y++) layers |= 1 << y;
        }
        return layers;
    }

    static int layers(int region, int code) {
        return LAYERS[region][code];
    }

    /** Whether the top surface covers the whole cell, so an actor may leave it in any direction. */
    static boolean flat(int code) {
        for (Box b : SHAPES[code]) {
            if (b.x0 == 0 && b.z0 == 0 && b.x1 == 1 && b.z1 == 1) {
                return b.y1 * 16 == 32 - Integer.numberOfLeadingZeros(LAYERS[CENTER][code]);
            }
        }
        return false;
    }

    static boolean water(int code) {
        return code == WATER || code > WATER_FLOW && code <= WATER_FALL;
    }

    /** Flowing water or powder snow: a body wades through it on the floor below. */
    static boolean wade(int code) {
        return code == POWDER_SNOW || code > WATER_FLOW && code < WATER_FALL;
    }

    /** Height of this fluid cell on its own, in blocks. */
    static float fluidHeight(int code) {
        return (code > WATER_FLOW && code < WATER_FALL ? code - WATER_FLOW : 8) / 9F;
    }

    static float friction(int code) {
        return switch (code) {
            case SLIME -> .8F;
            case ICE -> .98F;
            case BLUE_ICE -> .989F;
            default -> .6F;
        };
    }

    static boolean lava(int code) {
        return code == LAVA || code == LAVA_FLOW;
    }

    /** Neither slippery nor sticky. */
    static boolean normal(int code) {
        return friction(code) == .6F && speedFactor(code) == 1;
    }

    static float speedFactor(int code) {
        return code == SOUL_SAND || code == HONEY ? .4F : 1;
    }

    /**
     * FlowingFluid.getFlow of a water cell, from its four neighbours and the cells below them.
     * Writes x and z and returns false if a neighbour that matters is unknown.
     */
    static boolean flow(int code, int[] beside, int[] below, double[] out) {
        double x = 0, z = 0;
        for (int side = 0; side < 4; side++) {
            int next = beside[side], under = below[side];
            float distance = 0;
            if (next == UNKNOWN || next == WATER_FALL && code == WATER_FALL) return false;
            if (lava(next)) continue;
            if (water(next)) {
                distance = fluidHeight(code) - fluidHeight(next);
            } else if (under == UNKNOWN || water(under)) {
                boolean open = next == AIR || next == FIRE;
                boolean closed =
                        SHAPES[next].length > 0 && flat(next) && LAYERS[WHOLE][next] == FULL;
                if (!closed && (under == UNKNOWN || !open)) return false;
                if (open) distance = fluidHeight(code) - (fluidHeight(under) - 0.8888889F);
            }
            x += (side == 1 ? 1 : side == 3 ? -1 : 0) * distance;
            z += (side == 2 ? 1 : side == 0 ? -1 : 0) * distance;
        }
        double length = Math.sqrt(x * x + z * z);
        out[0] = length < 1e-5F ? 0 : x / length;
        out[1] = length < 1e-5F ? 0 : z / length;
        return true;
    }

    static boolean solid(int code) {
        return code == CUBE || code == FIXED;
    }

    static boolean ladder(int code) {
        return code >= LADDER && code < TRAPDOOR;
    }

    /** Collision reaches half a block into the cell above. */
    static boolean tall(int code) {
        return code == GATE || code == GATE + 2 || code >= FENCE && code < CORNER;
    }

    static boolean door(int code) {
        return code >= DOOR && code < PLATE;
    }

    /** A door, gate or trapdoor that a player can open and close by hand. */
    static boolean usable(int code) {
        return door(code) || code >= GATE && code < FENCE || code >= HATCH && code < HATCH + 16;
    }

    static boolean open(int code) {
        return (code - (door(code) ? DOOR : code < FENCE ? GATE : HATCH) & 1) != 0;
    }

    /** The other state of a cell that planning may change: mined or placed, opened or closed. */
    static int toggle(int code) {
        if (code <= CUBE) return code ^ 1;
        int base = door(code) ? DOOR : code < FENCE ? GATE : HATCH;
        return base + (code - base ^ 1);
    }

    /**
     * Direction of a ladder, or of an open trapdoor continuing the ladder below it; otherwise -1.
     */
    static int grip(int code, int below) {
        if (ladder(code)) return code - LADDER;
        int facing =
                code >= TRAPDOOR && code < BOTTOM_STAIR
                        ? code - TRAPDOOR
                        : code >= HATCH && code < HATCH + 16 && open(code)
                                ? (code - HATCH) / 4
                                : -1;
        return facing >= 0 && below == LADDER + facing ? facing : -1;
    }

    /** Safe to stand on, with its top at the top of the cell. */
    static boolean firm(int code) {
        return !avoided(code)
                && code != MAGMA
                && code != SLIME
                && !tall(code)
                && LAYERS[CENTER][code] >> 15 != 0;
    }

    /**
     * Height of a centred stance in this cell, in sixteenths above its base, or -1. Zero means
     * standing on a full-height surface in the cell below.
     */
    static int stand(int code, int below) {
        if (tall(below)) return -1;
        if (wade(code)) return firm(below) ? 0 : -1;
        int center = LAYERS[CENTER][code];
        if (center == 0) return firm(below) ? 0 : -1;
        if (center == FULL || (center & center + 1) != 0 || tall(code)) return -1;
        int height = Integer.bitCount(center);
        // Magma burns through anything thinner than a fifth of a block.
        return below == MAGMA && height <= 3 ? -1 : height;
    }
}
