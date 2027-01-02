package io.github.brainage04.pathfinding;

import static io.github.brainage04.pathfinding.BlockCodes.*;

import io.github.brainage04.pathfinding.BlockCodes.Box;
import io.github.brainage04.pathfinding.PlayerMotion.State;
import io.github.brainage04.pathfinding.PlayerMotion.World;

/** Exact segment vs collision shapes, aimed at face centers. Does not model entities. */
public record EditAim(int block, EnumFace face, double yaw, double pitch) {
    private static final double REACH = 4.5;
    private static final double STANDING_EYE = 1.62F, SNEAK_EYE = 1.27F;
    private static final EnumFace[] FACES = EnumFace.values();

    public enum EnumFace {
        UP(0, 1, 0),
        DOWN(0, -1, 0),
        WEST(-1, 0, 0),
        EAST(1, 0, 0),
        NORTH(0, 0, -1),
        SOUTH(0, 0, 1);
        final int x, y, z;

        EnumFace(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    static EditAim find(World w, State p, int target, boolean mine, boolean sneak) {
        double eye = p.y() + (sneak ? SNEAK_EYE : STANDING_EYE);
        for (EnumFace face : FACES) {
            int block =
                    mine
                            ? target
                            : w.cell(
                                    w.x(target) - face.x,
                                    w.y(target) - face.y,
                                    w.z(target) - face.z);
            if (block < 0 || !solid(w.cells()[block])) continue;
            double x = w.x(block) + (1 + face.x) * 0.5;
            double y = w.y(block) + (1 + face.y) * 0.5;
            double z = w.z(block) + (1 + face.z) * 0.5;
            double dx = x - p.x(), dy = y - eye, dz = z - p.z();
            if (dx * face.x + dy * face.y + dz * face.z >= 0
                    || dx * dx + dy * dy + dz * dz > REACH * REACH) continue;
            if (visible(w, block, p.x(), eye, p.z(), x, y, z)) {
                return new EditAim(
                        block,
                        face,
                        Math.toDegrees(Math.atan2(-dx, dz)),
                        Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz))));
            }
        }
        return null;
    }

    /** Aim at a door, gate or trapdoor. Either half of a door works. */
    static EditAim use(World w, State p, int target) {
        double eye = p.y() + STANDING_EYE;
        int halves = door(w.code(target)) ? 2 : 1;
        for (int half = halves - 1; half >= 0; half--) {
            int block = target + half * w.layer();
            Box[] shape = SHAPES[w.code(block)];
            for (int i = 0; i < 2 * shape.length; i++) {
                // The floor may hide all but the top edge of an open trapdoor.
                Box b = shape[i / 2];
                double rise = i % 2 == 0 ? .5 : .95;
                double x = w.x(block) + (b.x0() + b.x1()) / 2,
                        z = w.z(block) + (b.z0() + b.z1()) / 2;
                double y = w.y(block) + b.y0() + rise * (Math.min(1, b.y1()) - b.y0());
                double dx = x - p.x(), dy = y - eye, dz = z - p.z();
                if (dx * dx + dy * dy + dz * dz > REACH * REACH
                        || !visible(w, block, p.x(), eye, p.z(), x, y, z)) {
                    continue;
                }
                double ex = near(p.x(), x, w.x(block) + b.x0(), w.x(block) + b.x1());
                double ey = near(eye, y, w.y(block) + b.y0(), w.y(block) + Math.min(1, b.y1()));
                double ez = near(p.z(), z, w.z(block) + b.z0(), w.z(block) + b.z1());
                EnumFace face =
                        ey >= ex && ey >= ez
                                ? dy < 0 ? EnumFace.UP : EnumFace.DOWN
                                : ex >= ez
                                        ? dx > 0 ? EnumFace.WEST : EnumFace.EAST
                                        : dz > 0 ? EnumFace.NORTH : EnumFace.SOUTH;
                return new EditAim(
                        block,
                        face,
                        Math.toDegrees(Math.atan2(-dx, dz)),
                        Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz))));
            }
        }
        return null;
    }

    private static boolean visible(
            World w, int hit, double x, double y, double z, double tx, double ty, double tz) {
        for (int i = floorMin(x, tx); i <= Math.max(x, tx); i++) {
            for (int j = floorMin(y, ty); j <= Math.max(y, ty); j++) {
                for (int k = floorMin(z, tz); k <= Math.max(z, tz); k++) {
                    int block = w.cell(i, j, k), code = block < 0 ? UNKNOWN : w.code(block);
                    if (block == hit || code == AIR || water(code)) continue;
                    // An open gate has an outline but no collision. Treat all of it as in the way.
                    Box[] shape =
                            code == UNKNOWN || SHAPES[code].length == 0
                                    ? SHAPES[FIXED]
                                    : SHAPES[code];
                    for (Box b : shape) {
                        double enter =
                                Math.max(
                                        near(x, tx, i + b.x0(), i + b.x1()),
                                        Math.max(
                                                near(y, ty, j + b.y0(), j + b.y1()),
                                                near(z, tz, k + b.z0(), k + b.z1())));
                        double left =
                                Math.max(
                                        near(tx, x, i + b.x0(), i + b.x1()),
                                        Math.max(
                                                near(ty, y, j + b.y0(), j + b.y1()),
                                                near(tz, z, k + b.z0(), k + b.z1())));
                        if (Math.max(0, enter) < 1 - Math.max(0, left)) return false;
                    }
                }
            }
        }
        return true;
    }

    private static int floorMin(double a, double b) {
        return (int) Math.floor(Math.min(a, b));
    }

    // Fraction of the way from -> to at which a slab begins; from the other end, one minus where it
    // ends.
    private static double near(double from, double to, double low, double high) {
        if (from == to)
            return from > low && from < high ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        return ((to > from ? low : high) - from) / (to - from);
    }
}
