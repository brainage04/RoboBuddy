package io.github.brainage04.pathfinding;

import static io.github.brainage04.pathfinding.BlockCodes.*;
import static io.github.brainage04.pathfinding.PlayerMotion.*;

import io.github.brainage04.pathfinding.BlockCodes.Box;
import java.util.Arrays;

/** Sweeps of the standing 0.6 x 1.8 actor through BlockCodes shapes, and ladder and water rules. */
final class CourseCollision {
    static final float SOURCE_HEIGHT = 8 / 9F;
    static final double WATER_PUSH = .014;
    private static final float WATER_DRAG = .8F;
    private static final double FLUID_MARGIN = .001;
    static final double STEP = 0.6F;

    static int at(World w, double x, double y, double z) {
        int index = w.cell((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return index < 0 ? UNKNOWN : w.cells()[index] & 0xFF;
    }

    static double waterDepth(World w, State p) {
        return fluid(w, p.x(), p.y(), p.z(), false, null);
    }

    /**
     * EntityFluidInteraction.update for water or lava: surface height above the feet, or zero.
     * current receives the average flow in x and z; the result is NaN if that depends on an unknown
     * block.
     */
    static double fluid(World w, double px, double py, double pz, boolean lava, double[] current) {
        double reach = HALF - FLUID_MARGIN, bottom = py + FLUID_MARGIN, depth = 0;
        int x1 = (int) Math.ceil(px + reach) - 1, z1 = (int) Math.ceil(pz + reach) - 1;
        int y1 = (int) Math.ceil(py + w.tall() - FLUID_MARGIN) - 1, count = 0;
        double sumX = 0, sumZ = 0;
        double[] flow = null;
        for (int i = (int) Math.floor(px - reach); i <= x1; i++) {
            for (int j = (int) Math.floor(bottom); j <= y1; j++) {
                for (int k = (int) Math.floor(pz - reach); k <= z1; k++) {
                    int code = at(w, i, j, k);
                    if (code < WATER || !(lava ? code == LAVA || code == LAVA_FLOW : water(code)))
                        continue;
                    int over = at(w, i, j + 1, k);
                    boolean covered = lava ? over == LAVA || over == LAVA_FLOW : water(over);
                    double top = j + (covered ? 1 : fluidHeight(code));
                    if (top < bottom) continue;
                    depth = Math.max(depth, top - py);
                    if (current == null) continue;
                    if (flow == null) flow = new double[2];
                    if (lava
                            ? !still(w, i, j, k)
                            : code == WATER_FALL || !flow(w, i, j, k, code, flow))
                        return Double.NaN;
                    double scale = depth < .4 ? depth : 1;
                    sumX += flow[0] * scale;
                    sumZ += flow[1] * scale;
                    count++;
                }
            }
        }
        if (current != null) {
            boolean none = count == 0 || sumX * sumX + sumZ * sumZ < 1e-5F;
            current[0] = none ? 0 : sumX / count;
            current[1] = none ? 0 : sumZ / count;
        }
        return depth;
    }

    private static boolean flow(World w, int i, int j, int k, int code, double[] out) {
        int[] beside = {
            at(w, i, j, k - 1), at(w, i + 1, j, k), at(w, i, j, k + 1), at(w, i - 1, j, k)
        };
        int[] below = {
            at(w, i, j - 1, k - 1),
            at(w, i + 1, j - 1, k),
            at(w, i, j - 1, k + 1),
            at(w, i - 1, j - 1, k)
        };
        return BlockCodes.flow(code, beside, below, out);
    }

    // Source lava among other sources or walls, so that it does not flow.
    private static boolean still(World w, int i, int j, int k) {
        if (at(w, i, j, k) != LAVA) return false;
        for (int side = 0; side < 4; side++) {
            int x = i + (side == 1 ? 1 : side == 3 ? -1 : 0),
                    z = k + (side == 2 ? 1 : side == 0 ? -1 : 0);
            int next = at(w, x, j, z);
            if (next != LAVA && (!firm(next) && next != MAGMA || !flat(next))) return false;
        }
        return true;
    }

    /** Entity.updateFluidInteraction: push of a current on this velocity, added to it in place. */
    static void push(double[] velocity, double[] current) {
        double x = current[0] * WATER_PUSH, z = current[1] * WATER_PUSH, length = Math.hypot(x, z);
        if (length == 0) return;
        if (Math.abs(velocity[0]) < .003
                && Math.abs(velocity[1]) < .003
                && length < .0045000000000000005) {
            x *= .0045000000000000005 / length;
            z *= .0045000000000000005 / length;
        }
        velocity[0] += x;
        velocity[1] += z;
    }

    /**
     * Block that decides friction, speed and jump factors: half a block below the feet, in the
     * column of the supporting block nearest the actor.
     * Entity.getBlockPosBelowThatAffectsMyMovement.
     */
    static int beneath(
            World w, double x, double y, double z, boolean grounded, double mx, double mz) {
        long column = -1;
        if (grounded) {
            column = supporting(w, x, y, z, 0, 0);
            // Having just slid off an edge, the last block still counts.
            if (column < 0 && (mx != 0 || mz != 0)) column = supporting(w, x, y, z, mx, mz);
        }
        int i = column < 0 ? (int) Math.floor(x) : (int) (column >> 32),
                k = column < 0 ? (int) Math.floor(z) : (int) column;
        return at(w, i, y - .500001F, k);
    }

    // CollisionGetter.findSupportingBlock for the box moved back by (mx, mz): column x and z, or
    // -1.
    private static long supporting(World w, double x, double y, double z, double mx, double mz) {
        double nearest = Double.MAX_VALUE;
        double x0 = x - mx - HALF, x1 = x - mx + HALF, z0 = z - mz - HALF, z1 = z - mz + HALF;
        long column = -1;
        int top = (int) Math.floor(y - 1e-6);
        for (int j = top; j >= top - 1; j--) {
            for (int k = (int) Math.floor(z1); k >= (int) Math.floor(z0); k--) {
                for (int i = (int) Math.floor(x1); i >= (int) Math.floor(x0); i--) {
                    int block = at(w, i, j, k);
                    if (j < top && !tall(block)) continue;
                    for (Box b : SHAPES[block]) {
                        if (i + b.x0() >= x1 - EPSILON
                                || i + b.x1() <= x0 + EPSILON
                                || k + b.z0() >= z1 - EPSILON
                                || k + b.z1() <= z0 + EPSILON
                                || j + b.y0() >= y
                                || j + b.y1() <= y - 1e-6) continue;
                        double distance =
                                (i + .5 - x) * (i + .5 - x)
                                        + (j + .5 - y) * (j + .5 - y)
                                        + (k + .5 - z) * (k + .5 - z);
                        if (distance < nearest) {
                            nearest = distance;
                            column = (long) i << 32 | k;
                        }
                    }
                }
            }
        }
        return column;
    }

    /** Player.canFallAtLeast, negated. An unknown drop is not support. */
    static boolean supported(World w, double x, double y, double z, double drop) {
        double x0 = x - HALF + EPSILON,
                x1 = x + HALF - EPSILON,
                z0 = z - HALF + EPSILON,
                z1 = z + HALF - EPSILON;
        double y0 = y - drop - EPSILON;
        boolean found = false;
        for (int j = (int) Math.floor(y0) - 1; j < y; j++) {
            for (int k = (int) Math.floor(z0); k < z1; k++) {
                for (int i = (int) Math.floor(x0); i < x1; i++) {
                    int block = at(w, i, j, k);
                    if (block == UNKNOWN && j + 1 > y0) return false;
                    for (Box b : SHAPES[block]) {
                        found |=
                                i + b.x0() < x1
                                        && i + b.x1() > x0
                                        && j + b.y0() < y
                                        && j + b.y1() > y0
                                        && k + b.z0() < z1
                                        && k + b.z1() > z0;
                    }
                }
            }
        }
        return found;
    }

    // Entity.isFree: neither blocks nor any part of a cell that contains fluid.
    private static boolean free(World w, double x, double y, double z) {
        if (!Double.isFinite(clip(w, -1, x, y, z, 0, 0, 0))) return false;
        // Unlike blocks, a fluid cell counts when the actor merely touches it.
        for (int j = (int) Math.floor(y); j <= y + w.tall(); j++) {
            for (int k = (int) Math.floor(z - HALF); k <= z + HALF; k++) {
                for (int i = (int) Math.floor(x - HALF); i <= x + HALF; i++) {
                    int block = at(w, i, j, k);
                    if (water(block) || block == LAVA || block == LAVA_FLOW) return false;
                }
            }
        }
        return true;
    }

    /** Whether the actor touches lava or fire, or stands on magma. */
    static boolean burns(World w, State p) {
        double reach = HALF - FLUID_MARGIN;
        for (int j = (int) Math.floor(p.y() + FLUID_MARGIN);
                j < p.y() + w.tall() - FLUID_MARGIN;
                j++) {
            for (int k = (int) Math.floor(p.z() - reach); k < p.z() + reach; k++) {
                for (int i = (int) Math.floor(p.x() - reach); i < p.x() + reach; i++) {
                    int block = at(w, i, j, k);
                    if (lava(block) || block == FIRE) return true;
                }
            }
        }
        if (!p.grounded()) return false;
        // Block.stepOn is called for the block a fifth below the feet.
        long column = supporting(w, p.x(), p.y(), p.z(), 0, 0);
        return at(
                        w,
                        column < 0 ? p.x() : (int) (column >> 32),
                        p.y() - .2F,
                        column < 0 ? p.z() : (int) column)
                == MAGMA;
    }

    static boolean climbable(World w, double x, double y, double z) {
        return grip(at(w, x, y, z), at(w, x, y - 1, z)) >= 0;
    }

    static boolean support(int block) {
        return block >= SLIME && block <= BLUE_ICE
                || block >= BOTTOM_STAIR && block <= TOP_STAIR + 3
                || block == TOP_SLAB
                || block == HIGH_HATCH
                || block >= PANE && block < WATER;
    }

    // At cell center a 0.6-wide actor misses a vertical trapdoor by 1/80 block.
    // It is a valid landing target, but not a verified standing start.
    static boolean narrow(int block) {
        return block >= LADDER && block < BOTTOM_STAIR;
    }

    static boolean clear(World w, State p) {
        return Double.isFinite(clip(w, -1, p.x(), p.y(), p.z(), 0, 0, 0));
    }

    // Axis sweep, or overlap test (axis = -1). Sweep all crossed voxels, including fast
    // downward slime approaches. Unknown cells reject the candidate, never serve as a wall.
    private static double clip(
            World w,
            int axis,
            double x,
            double y,
            double z,
            double d,
            double expandX,
            double expandZ) {
        double x0 = x - HALF + Math.min(0, expandX), x1 = x + HALF + Math.max(0, expandX);
        double y0 = y, y1 = y + w.tall();
        double z0 = z - HALF + Math.min(0, expandZ), z1 = z + HALF + Math.max(0, expandZ);
        double dx = axis == 0 ? d : 0, dy = axis == 1 ? d : 0, dz = axis == 2 ? d : 0;
        int minX = (int) Math.floor(x0 + Math.min(0, dx) + EPSILON);
        int maxX = (int) Math.floor(x1 + Math.max(0, dx) - EPSILON);
        int minY = (int) Math.floor(y0 + Math.min(0, dy) + EPSILON);
        int maxY = (int) Math.floor(y1 + Math.max(0, dy) - EPSILON);
        int minZ = (int) Math.floor(z0 + Math.min(0, dz) + EPSILON);
        int maxZ = (int) Math.floor(z1 + Math.max(0, dz) - EPSILON);
        if (w.cell(minX, minY, minZ) < 0 || w.cell(maxX, maxY, maxZ) < 0) return Double.NaN;
        // Fences reach into the cell above, so look one row lower for them.
        for (int j = Math.max(0, minY - 1); j <= maxY; j++)
            for (int k = minZ; k <= maxZ; k++) {
                int base = j * w.layer() + k * w.width();
                for (int i = minX; i <= maxX; i++) {
                    int block = w.cells()[base + i] & 0xFF;
                    if (block == AIR || j < minY && !tall(block)) continue;
                    if (block == UNKNOWN) return Double.NaN;
                    for (Box box : SHAPES[block]) {
                        if (axis != 0
                                && (x1 <= i + box.x0() + EPSILON || x0 >= i + box.x1() - EPSILON))
                            continue;
                        if (axis != 1
                                && (y1 <= j + box.y0() + EPSILON || y0 >= j + box.y1() - EPSILON))
                            continue;
                        if (axis != 2
                                && (z1 <= k + box.z0() + EPSILON || z0 >= k + box.z1() - EPSILON))
                            continue;
                        if (axis == -1) return Double.NaN;
                        if (d > 0) {
                            double gap =
                                    axis == 0
                                            ? i + box.x0() - x1
                                            : axis == 1 ? j + box.y0() - y1 : k + box.z0() - z1;
                            if (gap >= -EPSILON && gap < d) d = Math.max(0, gap);
                        } else {
                            double gap =
                                    axis == 0
                                            ? i + box.x1() - x0
                                            : axis == 1 ? j + box.y1() - y0 : k + box.z1() - z0;
                            if (gap <= EPSILON && gap > d) d = Math.min(0, gap);
                        }
                    }
                }
            }
        return d;
    }

    private record Move(double x, double y, double z) {
        double length2() {
            return x * x + z * z;
        }
    }

    private static Move slide(World w, State p, double base, double dx, double dy, double dz) {
        double x = p.x(), y = base + dy, z = p.z();
        if (Math.abs(dx) >= Math.abs(dz)) {
            if (dx != 0) dx = clip(w, 0, x, y, z, dx, 0, 0);
            if (dz != 0) dz = clip(w, 2, x + dx, y, z, dz, 0, 0);
        } else {
            dz = clip(w, 2, x, y, z, dz, 0, 0);
            if (dx != 0) dx = clip(w, 0, x, y, z + dz, dx, 0, 0);
        }
        return new Move(dx, dy, dz);
    }

    /**
     * 26.3 Entity.collide: try each collision-box edge up to the step height, lowest first, and
     * keep the first that gets farther than the blocked move. Null if an unknown cell could matter.
     */
    private static Move stepUp(
            World w, State p, double dx, double dz, Move blocked, boolean landed) {
        double base = landed ? p.y() + blocked.y : p.y();
        double x0 = p.x() - HALF + Math.min(0, dx), x1 = p.x() + HALF + Math.max(0, dx);
        double z0 = p.z() - HALF + Math.min(0, dz), z1 = p.z() + HALF + Math.max(0, dz);
        double y0 = landed ? base : base - 1e-5F, y1 = base + w.tall() + STEP;
        float[] heights = new float[8];
        int count = 0;
        for (int j = (int) Math.floor(y0) - 1; j < y1; j++) {
            for (int k = (int) Math.floor(z0); k < z1; k++) {
                for (int i = (int) Math.floor(x0); i < x1; i++) {
                    int block = at(w, i, j, k);
                    if (block == AIR || j + 1 <= y0 && !tall(block)) continue;
                    if (block == UNKNOWN) return null;
                    boolean touched = false;
                    for (Box b : SHAPES[block]) {
                        touched |=
                                i + b.x0() < x1
                                        && i + b.x1() > x0
                                        && j + b.y0() < y1
                                        && j + b.y1() > y0
                                        && k + b.z0() < z1
                                        && k + b.z1() > z0;
                    }
                    if (!touched) continue;
                    for (Box b : SHAPES[block]) {
                        for (int end = 0; end < 2; end++) {
                            float height = (float) (j + (end == 0 ? b.y0() : b.y1()) - base);
                            if (height < 0 || height > (float) STEP || height == (float) blocked.y)
                                continue;
                            if (count == heights.length)
                                heights = Arrays.copyOf(heights, 2 * count);
                            heights[count++] = height;
                        }
                    }
                }
            }
        }
        Arrays.sort(heights, 0, count);
        for (int n = 0; n < count; n++) {
            if (n > 0 && heights[n] == heights[n - 1]) continue;
            double up = heights[n] == 0 ? 0 : clip(w, 1, p.x(), base, p.z(), heights[n], 0, 0);
            Move step = slide(w, p, base, dx, up, dz);
            if (!Double.isFinite(step.x + step.y + step.z)) return null;
            if (step.length2() > blocked.length2())
                return new Move(step.x, step.y + base - p.y(), step.z);
        }
        return blocked;
    }

    // (vx, vz) is the velocity kept by an unobstructed actor; sneaking may shorten the attempted
    // (dx, dz).
    static State move(
            World w,
            State p,
            double vx,
            double dy,
            double vz,
            double dx,
            double dz,
            boolean sprint,
            Input keys,
            float drag,
            boolean modern,
            double depth,
            double lava,
            double fallen,
            boolean stuck) {
        double x = p.x(), y = p.y(), z = p.z();
        boolean water = depth > 0;
        double rise = dy == 0 ? 0 : clip(w, 1, x, y, z, dy, 0, 0);
        Move m = slide(w, p, y, dx, rise, dz);
        if (!Double.isFinite(m.x + m.y + m.z)) return null;
        boolean landed = dy < 0 && rise != dy;
        if (modern && (p.grounded() || landed) && (dx != m.x || dz != m.z)) {
            m = stepUp(w, p, dx, dz, m, landed);
            if (m == null) return null;
        } else if ((p.grounded() || landed) && (dx != m.x || dz != m.z)) {
            Move step = slide(w, p, y, dx, clip(w, 1, x, y, z, STEP, 0, 0), dz);
            double clearance = clip(w, 1, x, y, z, STEP, dx, dz);
            if (!Double.isFinite(clearance + step.x + step.y + step.z)) return null;
            if (clearance < STEP) {
                Move low = slide(w, p, y, dx, clearance, dz);
                if (!Double.isFinite(low.x + low.z)) return null;
                if (low.length2() > step.length2()) step = low;
            }
            if (step.length2() > m.length2()) {
                double down = clip(w, 1, x + step.x, y + step.y, z + step.z, dy - step.y, 0, 0);
                if (!Double.isFinite(down)) return null;
                m = new Move(step.x, step.y + down, step.z);
            }
        }
        if (!modern || !negligible(dx, dy, dz, m.x, m.y, m.z)) {
            x += m.x;
            y += m.y;
            z += m.z;
        }
        boolean wall = obstructed(dx, m.x, modern) || obstructed(dz, m.z, modern);
        boolean blocked = wall && !(modern && glances(keys, m.x, m.z));
        boolean ground = dy < 0 && dy != m.y;
        double vy = dy == m.y ? dy : 0;
        int beneath = -1;
        double entered = 0;
        if (modern) {
            double[] current = new double[2];
            entered = fluid(w, x, y, z, false, current);
            if (Double.isNaN(entered)) return null;
            if (!water && entered > 0) {
                // LivingEntity.checkFallDamage notices the water, and its current, during the move.
                double[] pushed = {vx, vz};
                push(pushed, current);
                vx = pushed[0];
                vz = pushed[1];
            }
        }
        if (obstructed(dx, m.x, modern)) vx = 0;
        if (obstructed(dz, m.z, modern)) vz = 0;
        if (modern) {
            int feet = at(w, x, y, z);
            // A faster fall would land on powder snow instead of sinking in.
            if (feet == POWDER_SNOW && fallen > 2.5) return null;
            if (stuck) vx = vz = vy = 0;
            fallen =
                    entered > 0 || feet == POWDER_SNOW
                            ? 0
                            : fallDistance(fallen, water ? 0 : m.y, ground);
            float slowed = speedFactor(feet);
            beneath = beneath(w, x, y, z, ground, m.x, m.z);
            if (slowed == 1 && !water(feet)) slowed = speedFactor(beneath);
            vx *= slowed;
            vz *= slowed;
        }
        if (water) {
            // LivingEntity.travelInWater, then jumpOutOfFluid from the height before the move.
            if (wall && climbable(w, x, y, z)) vy = .2;
            vx *= WATER_DRAG;
            vz *= WATER_DRAG;
            vy = vy * WATER_DRAG - GRAVITY / 16;
            if (wall && free(w, x + vx, p.y() + vy + STEP, z + vz)) vy = .3F;
            return new State(
                    x, y, z, vx, vy, vz, ground, sprint, blocked, keys.sneak(), fallen, beneath);
        }
        if (lava > 0) {
            // LivingEntity.travelInLava
            vx *= .5;
            vz *= .5;
            if (fluid(w, x, y, z, true, null) <= .4) vy = vy * .8F - (sprint ? 0 : GRAVITY / 16);
            else vy *= .5;
            vy -= GRAVITY / 4;
            if (wall && free(w, x + vx, p.y() + vy + STEP, z + vz)) vy = .3F;
            return new State(
                    x, y, z, vx, vy, vz, ground, sprint, blocked, keys.sneak(), fallen, beneath);
        }
        if (ground && at(w, x, y - .2, z) == SLIME && !keys.sneak()) {
            if (modern) return null;
            vy = -dy;
            if (vy < .1) {
                vx *= .4 + vy * .2;
                vz *= .4 + vy * .2;
            }
        }
        if ((wall || keys.jump()) && climbable(w, x, y, z)) vy = .2;
        vx *= drag;
        vz *= drag;
        vy = afterGravity(vy);
        if (modern && !ground && vy / .98F + .08 < -.08 && slides(w, p, x, y, z)) {
            // HoneyBlock.doSlideMovement
            double speed = vy / .98F + .08;
            if (speed < -.13) {
                vx *= -.05 / speed;
                vz *= -.05 / speed;
            }
            vy = (-.05 - .08) * .98F;
            fallen = 0;
        }
        return new State(
                x, y, z, vx, vy, vz, ground, sprint, blocked, keys.sneak(), fallen, beneath);
    }

    // HoneyBlock.isSlidingDown for any block the actor touched during this tick.
    private static boolean slides(World w, State from, double x, double y, double z) {
        double reach = HALF - 1e-5;
        double x0 = Math.min(x, from.x()) - reach, x1 = Math.max(x, from.x()) + reach;
        double z0 = Math.min(z, from.z()) - reach, z1 = Math.max(z, from.z()) + reach;
        for (int j = (int) Math.floor(y + 1e-5); j < y + w.tall() - 1e-5; j++) {
            for (int k = (int) Math.floor(z0); k < z1; k++) {
                for (int i = (int) Math.floor(x0); i < x1; i++) {
                    if (at(w, i, j, k) != HONEY || y > j + .9375 - EPSILON) continue;
                    double limit = .4375 + 0.6F / 2;
                    if (Math.abs(i + .5 - x) + EPSILON > limit
                            || Math.abs(k + .5 - z) + EPSILON > limit) return true;
                }
            }
        }
        return false;
    }
}
