package io.github.brainage04.pathfinding;

/**
 * Edge weights in tenths of a 26.3 tick, measured by running ActionExecutor against PlayerMotion.
 * CalibrationTest repeats the measurement and fails when a weight drifts.
 */
final class MoveCosts {
    static final int TENTHS = 10;
    static final int MAX_GAP = 3;

    /** Deepest modeled plunge. Water cancels fall damage at any depth. */
    static final int MAX_PLUNGE = 20;

    static final MoveCosts WALKING = new MoveCosts(46, 66, 90, 53, 80, 50, 10);
    static final MoveCosts SPRINTING = new MoveCosts(36, 51, 90, 60, 72, 30, 0, 111, 111, 126);

    static final int SWIM = 97, SWIM_DIAGONAL = 124, WATER_EXIT = 110;
    static final int CLIMB_UP = 85, CLIMB_DOWN = 67, CLIMB_EXIT = 130;
    static final int PLACE = 77, PILLAR = 100;
    static final int USE = 69;

    /** Time on a slow or slippery floor, and in powder snow, in tenths of an ordinary step. */
    private static final int ORDINARY = 10, STICKY = 17, SLIPPERY = 28, SNOW = 24;

    /**
     * Surface swimming speed in still water and what a current adds or takes away, in blocks per
     * tick.
     */
    private static final double SWIM_SPEED = 0.103, WITH = 0.04, AGAINST = 0.06;

    /** Lava hurts all the while, but there is only one way: out. */
    static final int LAVA_STROKE = 300;

    /**
     * stairsDown is a stair descended forward; stepDown is a bare step of more than a quarter
     * block.
     */
    final int walk, diagonal, jump, stairsDown, stepDown;

    private final int[] drop = new int[MAX_PLUNGE + 1], plunge = new int[MAX_PLUNGE + 1];
    private final int[] gap;

    /**
     * Admissible rates: per block along an axis, per diagonal, and per block of height beyond
     * those.
     */
    final int axisRate, diagonalRate, riseRate, fallRate;

    private MoveCosts(
            int walk,
            int diagonal,
            int jump,
            int stairsDown,
            int stepDown,
            int dropBase,
            int plungeBase,
            int... gap) {
        this.walk = walk;
        this.diagonal = diagonal;
        this.jump = jump;
        this.stairsDown = stairsDown;
        this.stepDown = stepDown;
        this.gap = gap;
        double vy = 0, fallen = 0;
        int ticks = 0;
        for (int depth = 1; depth <= MAX_PLUNGE; depth++) {
            while (fallen < depth) {
                vy = PlayerMotion.afterGravity(vy);
                fallen -= vy;
                ticks++;
            }
            drop[depth] = dropBase + TENTHS * ticks;
            plunge[depth] = plungeBase + TENTHS * plungeTicks(depth);
        }
        int axis = Math.min(walk, stroke(1));
        for (int i = 0; i < gap.length; i++) axis = Math.min(axis, gap[i] / (i + 2));
        axisRate = axis;
        diagonalRate = Math.min(Math.min(diagonal, SWIM_DIAGONAL), 2 * axis);
        // Stairs change height at walking speed.
        riseRate =
                Math.min(
                        Math.min(walk, Math.min(WATER_EXIT, CLIMB_EXIT)) - axis,
                        Math.min(CLIMB_UP, PILLAR));
        // Walking down from a stair to a low floor can cross two cells.
        int fall = Math.min((stairsDown - axis) / 2, CLIMB_DOWN);
        for (int depth = 1; depth <= MAX_PLUNGE; depth++) {
            fall = Math.min(fall, (Math.min(drop[depth], plunge[depth]) - axis) / depth);
        }
        fallRate = fall;
    }

    // Vertical motion alone, from the brink until an actor holding jump treads at the surface.
    private static int plungeTicks(int depth) {
        double y = depth, vy = 0;
        boolean wet = false;
        int ticks = 0;
        while (!wet || y < PlayerMotion.TREAD_LOW || Math.abs(vy) > PlayerMotion.TREAD_SPEED) {
            boolean water = y <= CourseCollision.SOURCE_HEIGHT;
            wet |= water;
            if (water) vy += 0.04F;
            y += vy;
            vy = water ? vy * 0.8F - PlayerMotion.GRAVITY / 16 : PlayerMotion.afterGravity(vy);
            ticks++;
        }
        return ticks;
    }

    private static int pace(int floor, int inside) {
        if (inside == BlockCodes.POWDER_SNOW) return SNOW;
        if (BlockCodes.speedFactor(floor) != 1) return STICKY;
        return BlockCodes.friction(floor) > .6F ? SLIPPERY : ORDINARY;
    }

    /**
     * Cost of a level step between two stances, given the floor of each and what is in its feet
     * cell.
     */
    static int paced(int cost, int floor, int inside, int nextFloor, int nextInside) {
        int pace = pace(floor, inside) + pace(nextFloor, nextInside);
        return pace == 2 * ORDINARY ? cost : cost * pace / (2 * ORDINARY);
    }

    /** Cost of a cardinal step through water, with the component of the current along it. */
    static int stroke(double along) {
        return along == 0
                ? SWIM
                : (int) (TENTHS / (SWIM_SPEED + along * (along > 0 ? WITH : AGAINST)));
    }

    int drop(int depth) {
        return drop[depth];
    }

    int plunge(int depth) {
        return plunge[depth];
    }

    /** Number of empty floor cells crossed by the longest modeled jump. */
    int maxGap() {
        return gap.length;
    }

    int gap(int empty) {
        return gap[empty - 1];
    }
}
