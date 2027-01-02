package io.github.brainage04.pathfinding;

import static io.github.brainage04.pathfinding.BlockCodes.solid;

/**
 * Offline standing-player predictor (26.3 by default). Ordinary dry full cubes or an explicitly
 * shaped world. Default attributes, no effects or entities. Inputs are forward and jump pulses, not
 * held auto-jump, except that holding jump keeps rising in water and on ladders. MODERN shaped
 * worlds support every BlockCodes block except slime, waterfalls and flowing lava, and no
 * sprint-swimming. State velocities are post-drag delta movement, NOT position differences.
 * Relative to the snapshot origin. Unsupported sweeps return null, never an invented floor.
 */
public final class PlayerMotion {
    static final double HALF = 0.6F / 2;
    static final double HEIGHT = 1.8F;
    static final double EPSILON = 1e-7;
    static final double GRAVITY = 0.08;
    static final double VERTICAL_DRAG = 0.98F;
    static final double GROUND_DRAG = 0.6F * 0.91F;
    static final double AIR_DRAG = 0.91F;
    static final double JUMP_SPEED = 0.42F;
    private static final double SPRINT_IMPULSE = 0.2;
    private static final float LEGACY_GROUND_NUMERATOR = 0.16277136F;
    private static final float LEGACY_DRAG = (float) GROUND_DRAG;
    private static final int ANGLE_STEPS = 1 << 16;
    private static final float RAD_TO_INDEX = 10430.378F;
    private static final double EDGE_INCREMENT = 0.05;
    private static final double INPUT_SCALE = 0.98F;
    private static final double SNEAK_FACTOR = 0.3F;
    private static final double WALK = 0.1F, SPRINT = 0.13F;
    private static final double AIR_WALK = 0.02F, AIR_SPRINT = 0.025999999F;
    private static final float WATER_SPEED = 0.02F, WATER_LIFT = 0.04F;
    private static final double MINOR_COLLISION_COSINE = Math.cos(0.13962634F);
    // Lowest feet height within its surface cell, and largest vertical speed, of an actor treading
    // water.
    static final double TREAD_LOW = 0.3, TREAD_SPEED = 0.25;
    // Entity.getFluidJumpThreshold: in shallower water a grounded jump is an ordinary one.
    private static final double WATER_JUMP_DEPTH = 0.4;

    private PlayerMotion() {}

    /** Companion policy is an explicit per-actor choice, never inferred from version or match. */
    public enum EnumProfile {
        MODERN(0.003),
        // Java 1.15–1.19 dry sprint model: per-axis trim, float yaw table and cached air speed.
        // Not the optional companion's 1.8-style cutoff or slipperiness formula.
        JAVA_1_15_TO_1_19(0.003),
        COMPANION_LEGACY(0.005);

        private final double cutoff;

        EnumProfile(double cutoff) {
            this.cutoff = cutoff;
        }

        double trim(double velocity) {
            return Math.abs(velocity) < cutoff ? 0 : velocity;
        }
    }

    /**
     * Older airborne acceleration uses the last sprint state. A wall hit can cancel the next
     * sprint; from 26.3 pass horizontalCollision only when minorHorizontalCollision is false.
     * MODERN slows a tick after sneaking starts and stays slow a tick after it ends, so it needs
     * the last sneak key. fallen is Entity.fallDistance: MODERN edge protection also holds an actor
     * that has barely left the ground, as on a ladder beside a ledge. beneath is the BlockCodes
     * value of Entity.getBlockPosBelowThatAffectsMyMovement, or -1 to look it up. It outlasts the
     * contact by a tick, so a position cannot always tell.
     */
    public record State(
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz,
            boolean grounded,
            boolean previousSprint,
            boolean horizontalCollision,
            boolean previousSneak,
            double fallen,
            int beneath) {
        public State(
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                boolean grounded,
                boolean previousSprint,
                boolean horizontalCollision,
                boolean previousSneak,
                double fallen) {
            this(
                    x,
                    y,
                    z,
                    vx,
                    vy,
                    vz,
                    grounded,
                    previousSprint,
                    horizontalCollision,
                    previousSneak,
                    fallen,
                    -1);
        }

        public State(
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                boolean grounded,
                boolean previousSprint,
                boolean horizontalCollision,
                boolean previousSneak) {
            this(
                    x,
                    y,
                    z,
                    vx,
                    vy,
                    vz,
                    grounded,
                    previousSprint,
                    horizontalCollision,
                    previousSneak,
                    0);
        }

        public State(
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                boolean grounded,
                boolean previousSprint,
                boolean horizontalCollision) {
            this(x, y, z, vx, vy, vz, grounded, previousSprint, horizontalCollision, false);
        }

        public State(
                double x,
                double y,
                double z,
                double vx,
                double vy,
                double vz,
                boolean grounded,
                boolean previousSprint) {
            this(x, y, z, vx, vy, vz, grounded, previousSprint, false);
        }

        public State(
                double x, double y, double z, double vx, double vy, double vz, boolean grounded) {
            this(x, y, z, vx, vy, vz, grounded, false);
        }

        public static State standing(double x, double y, double z) {
            return new State(x, y, z, 0, -GRAVITY * VERTICAL_DRAG, 0, true);
        }
    }

    public record Input(double yaw, boolean forward, boolean jump, boolean sprint, boolean sneak) {
        public static final Input COAST = new Input(0, false, false, false, false);
        public static final Input BRAKE = new Input(0, false, false, false, true);
    }

    /**
     * Same encoding as ActionPlanner. The caller owns cells; freeze for the duration of a tick.
     * tall is the height of the actor: at most a player's, for which planning always leaves room.
     */
    public record World(int width, int depth, byte[] cells, boolean shaped, double tall) {
        public World(int width, int depth, byte[] cells, boolean shaped) {
            this(width, depth, cells, shaped, HEIGHT);
        }

        public World(int width, int depth, byte[] cells) {
            this(width, depth, cells, false);
        }

        public World {
            if (width <= 0
                    || depth <= 0
                    || (long) width * depth > cells.length
                    || cells.length % (width * depth) != 0) {
                throw new IllegalArgumentException("Invalid snapshot dimensions");
            }
        }

        int layer() {
            return width * depth;
        }

        int x(int cell) {
            return cell % width;
        }

        int z(int cell) {
            return cell % layer() / width;
        }

        int y(int cell) {
            return cell / layer();
        }

        int cell(int x, int y, int z) {
            if (x < 0
                    || x >= width
                    || z < 0
                    || z >= depth
                    || y < 0
                    || y >= cells.length / layer()) {
                return -1;
            }
            return x + width * z + y * layer();
        }

        boolean stance(int feet) {
            return feet >= layer()
                    && feet < cells.length - layer()
                    && (solid(cells[feet - layer()])
                            || shaped && CourseCollision.support(cells[feet - layer()]))
                    && cells[feet] == ActionPlanner.AIR
                    && cells[feet + layer()] == ActionPlanner.AIR;
        }

        /**
         * A feet cell the actor can occupy without falling: a floor, a ladder or the water surface.
         */
        boolean holds(int feet) {
            if (!shaped) return stance(feet);
            if (feet < layer() || feet >= cells.length - layer()) return false;
            int head = code(feet + layer());
            if (BlockCodes.water(head) || BlockCodes.wade(head) || BlockCodes.lava(head))
                return false;
            double floor = suspends(feet) ? 0 : floorHeight(feet);
            return floor >= 0
                    && clear(
                            new State(
                                    x(feet) + 0.5, y(feet) + floor, z(feet) + 0.5, 0, 0, 0, true));
        }

        /** Whether the actor hangs on a ladder or floats here instead of standing. */
        boolean suspends(int feet) {
            return shaped && (fluid(feet) || grip(feet) >= 0);
        }

        /** A cell in which the actor floats at the surface. */
        boolean fluid(int feet) {
            return code(feet) == BlockCodes.WATER || code(feet) == BlockCodes.LAVA;
        }

        /** Facing of the ladder, or of the open trapdoor above one, that holds the actor; or -1. */
        int grip(int feet) {
            return shaped ? BlockCodes.grip(code(feet), code(feet - layer())) : -1;
        }

        /** Height of the floor above the base of this feet cell, or -1 if there is none. */
        double floorHeight(int feet) {
            if (!shaped) return stance(feet) ? 0 : -1;
            int height = BlockCodes.stand(code(feet), code(feet - layer()));
            return height < 0 ? -1 : height / 16.0;
        }

        int code(int cell) {
            return cells[cell] & 0xFF;
        }

        boolean landable(int feet) {
            return stance(feet)
                    || shaped
                            && feet >= layer()
                            && feet < cells.length - layer()
                            && CourseCollision.narrow(cells[feet - layer()])
                            && cells[feet] == ActionPlanner.AIR
                            && cells[feet + layer()] == ActionPlanner.AIR;
        }

        // Return air, solid, or unknown. Even a partly unknown footprint is unsupported.
        private int volume(int x0, int x1, int y0, int y1, int z0, int z1) {
            if (cell(x0, y0, z0) < 0 || cell(x1, y1, z1) < 0) return -1;
            int occupied = 0;
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    int base = layer() * y + width * z;
                    for (int x = x0; x <= x1; x++) {
                        byte value = cells[base + x];
                        if (solid(value)) occupied = 1;
                        else if (value != ActionPlanner.AIR) return -1;
                    }
                }
            }
            return occupied;
        }

        boolean clear(State p) {
            return Double.isFinite(p.x)
                    && Double.isFinite(p.y)
                    && Double.isFinite(p.z)
                    && (shaped
                            ? CourseCollision.clear(this, p)
                            : volume(
                                            low(p.x),
                                            high(p.x),
                                            floor(p.y + EPSILON),
                                            floor(p.y + tall - EPSILON),
                                            low(p.z),
                                            high(p.z))
                                    == 0);
        }

        private boolean supported(double x, double y, double z) {
            return supported(x, y, z, CourseCollision.STEP);
        }

        private boolean supported(double x, double y, double z, double drop) {
            if (shaped) return CourseCollision.supported(this, x, y, z, drop);
            int floor = floor(y - EPSILON);
            return volume(low(x), high(x), floor, floor, low(z), high(z)) == 1;
        }
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    private static int low(double center) {
        return floor(center - HALF + EPSILON);
    }

    private static int high(double center) {
        return floor(center + HALF - EPSILON);
    }

    private static double backOff(double delta) {
        return Math.abs(delta) <= EDGE_INCREMENT ? 0 : delta - Math.copySign(EDGE_INCREMENT, delta);
    }

    // At sub-block speeds a leading face can enter at most one new slab on each axis.
    private static double horizontal(
            World w, boolean xAxis, double x, double y, double z, double delta) {
        if (delta == 0) return 0;
        double center = xAxis ? x : z;
        double face = center + Math.copySign(HALF, delta);
        int edge = delta > 0 ? high(center) + 1 : low(center) - 1;
        double limit = (delta > 0 ? edge : edge + 1) - face;
        if (delta > 0 ? delta <= limit : delta >= limit) return delta;
        int bottom = floor(y + EPSILON), top = floor(y + w.tall - EPSILON);
        int collision =
                xAxis
                        ? w.volume(edge, edge, bottom, top, low(z), high(z))
                        : w.volume(low(x), high(x), bottom, top, edge, edge);
        return collision < 0 ? Double.NaN : collision == 0 ? delta : limit;
    }

    static double vertical(World w, double x, double y, double z, double delta) {
        if (delta == 0) return 0;
        double face = delta > 0 ? y + w.tall : y;
        int edge = delta > 0 ? floor(face - EPSILON) + 1 : floor(face + EPSILON) - 1;
        double limit = (delta > 0 ? edge : edge + 1) - face;
        if (delta > 0 ? delta <= limit : delta >= limit) return delta;
        int collision = w.volume(low(x), high(x), edge, edge, low(z), high(z));
        return collision < 0 ? Double.NaN : collision == 0 ? delta : limit;
    }

    // LegacyMath quantizes before looking up a float sine. Calculate the selected entry
    // directly instead of allocating the entire client table for an offline predictor.
    private static float legacySin(float angle, int phase) {
        int index = (int) (angle * RAD_TO_INDEX + phase) & (ANGLE_STEPS - 1);
        return (float) Math.sin(index * Math.PI * 2 / ANGLE_STEPS);
    }

    // Entity.checkFallDamage on land.
    static double fallDistance(double fallen, double dy, boolean grounded) {
        return grounded ? 0 : dy < 0 ? fallen - (float) dy : fallen;
    }

    // Entity.move ignores a horizontal obstruction of less than 1e-5; older versions compared
    // exactly.
    static boolean obstructed(double wanted, double moved, boolean modern) {
        return modern ? !(Math.abs(moved - wanted) < 1e-5F) : moved != wanted;
    }

    // Entity.move keeps the old position when almost all of a real movement was blocked.
    static boolean negligible(double dx, double dy, double dz, double mx, double my, double mz) {
        double moved = mx * mx + my * my + mz * mz;
        return moved <= 1e-7 && dx * dx + dy * dy + dz * dz - moved >= 1e-7;
    }

    /** LocalPlayer.isHorizontalCollisionMinor: a wall met within eight degrees keeps the sprint. */
    static boolean glances(Input keys, double mx, double mz) {
        double length2 = mx * mx + mz * mz;
        if (!keys.forward || length2 < 1e-5F) return false;
        double angle = Math.toRadians(keys.yaw);
        return mz * Math.cos(angle) - mx * Math.sin(angle)
                > MINOR_COLLISION_COSINE * Math.sqrt(length2);
    }

    static double afterGravity(double vy) {
        return (vy - GRAVITY) * VERTICAL_DRAG;
    }

    /** LivingEntity.aiStep/jumpFromGround/travelInAir, Player.getFlyingSpeed, Entity.move. */
    public static State tick(World w, State p, Input keys) {
        return tick(w, p, keys, EnumProfile.MODERN);
    }

    public static State tick(World w, State p, Input keys, EnumProfile profile) {
        if (!w.clear(p)) return null;
        boolean modern = profile == EnumProfile.MODERN;
        if (w.shaped && !modern && (profile == EnumProfile.COMPANION_LEGACY || keys.sneak))
            return null;
        double[] current = w.shaped && modern ? new double[2] : null;
        double depth = w.shaped ? CourseCollision.fluid(w, p.x, p.y, p.z, false, current) : 0;
        if (Double.isNaN(depth)) return null;
        boolean water = depth > 0;
        if (water && (!modern || keys.sprint)) return null;
        double lava =
                w.shaped
                        ? CourseCollision.fluid(
                                w, p.x, p.y, p.z, true, modern ? new double[2] : null)
                        : 0;
        if (Double.isNaN(lava) || lava > 0 && (water || !modern)) return null;
        int ground =
                !w.shaped || !p.grounded
                        ? 0
                        : modern
                                ? p.beneath >= 0
                                        ? p.beneath
                                        : CourseCollision.beneath(w, p.x, p.y, p.z, true, 0, 0)
                                : CourseCollision.at(w, p.x, p.y - .5000001, p.z);
        if (modern && ground == BlockCodes.SLIME) return null;
        float friction = BlockCodes.friction(ground);
        int inside = w.shaped && modern ? CourseCollision.at(w, p.x, p.y, p.z) : 0;
        double vx = p.vx, vz = p.vz;
        if (water) {
            double[] pushed = {vx, vz};
            CourseCollision.push(pushed, current);
            vx = pushed[0];
            vz = pushed[1];
        }
        double vy = profile.trim(water && keys.sneak ? p.vy - WATER_LIFT : p.vy);
        boolean jump = p.grounded && keys.jump && Math.max(depth, lava) <= WATER_JUMP_DEPTH;
        boolean sprint =
                keys.sprint && !(profile != EnumProfile.COMPANION_LEGACY && p.horizontalCollision);
        if (profile != EnumProfile.MODERN) {
            vx = profile.trim(vx);
            vz = profile.trim(vz);
            float yaw = (float) keys.yaw;
            if (jump) {
                vy = JUMP_SPEED;
                if (sprint) {
                    float angle = yaw * (float) (Math.PI / 180);
                    vx -= legacySin(angle, 0) * (float) SPRINT_IMPULSE;
                    vz += legacySin(angle, ANGLE_STEPS / 4) * (float) SPRINT_IMPULSE;
                }
            }
            if (keys.forward) {
                boolean companion = profile == EnumProfile.COMPANION_LEGACY;
                float speed;
                if (!p.grounded) {
                    speed = (float) (p.previousSprint ? AIR_SPRINT : AIR_WALK);
                } else if (companion) {
                    speed =
                            (float) (keys.sprint ? SPRINT : WALK)
                                    * (LEGACY_GROUND_NUMERATOR
                                            / (LEGACY_DRAG * LEGACY_DRAG * LEGACY_DRAG));
                } else {
                    speed =
                            (float) (WALK * (sprint ? 1.0 + 0.3F : 1.0))
                                    * (0.21600002F / (friction * friction * friction));
                }
                float push = (float) (INPUT_SCALE * (keys.sneak ? SNEAK_FACTOR : 1)) * speed;
                float angle =
                        companion ? yaw * (float) Math.PI / 180 : yaw * (float) (Math.PI / 180);
                vx -= push * legacySin(angle, 0);
                vz += push * legacySin(angle, ANGLE_STEPS / 4);
            }
        } else {
            if (vx * vx + vz * vz < profile.cutoff * profile.cutoff) vx = vz = 0;
            boolean sticky = inside == BlockCodes.HONEY || ground == BlockCodes.HONEY;
            if (jump) vy = Math.max(vy, sticky ? 0.42F * 0.5F : JUMP_SPEED);
            else if ((water || lava > 0) && keys.jump) vy += WATER_LIFT;
            double speed =
                    water || lava > 0
                            ? WATER_SPEED
                            : p.grounded && friction > .6F
                                    ? (float) (sprint ? SPRINT : WALK)
                                            * (0.21600002F / (friction * friction * friction))
                                    : p.grounded
                                            ? (sprint ? SPRINT : WALK)
                                            : (sprint ? AIR_SPRINT : AIR_WALK);
            double push =
                    keys.forward ? INPUT_SCALE * speed * (p.previousSneak ? SNEAK_FACTOR : 1) : 0;
            if (jump && sprint) push += SPRINT_IMPULSE;
            if (push != 0) {
                double angle = Math.toRadians(keys.yaw);
                vx -= push * Math.sin(angle);
                vz += push * Math.cos(angle);
            }
        }
        if (!(Math.abs(vx) < 1 && Math.abs(vy) < (w.shaped ? 4 : 1) && Math.abs(vz) < 1))
            return null;
        boolean climbing =
                w.shaped && !water && lava == 0 && CourseCollision.climbable(w, p.x, p.y, p.z);
        double fallen = water || climbing ? 0 : lava > 0 ? p.fallen * .5 : p.fallen;
        if (climbing) {
            vx = Math.clamp(vx, -.15F, .15F);
            vz = Math.clamp(vz, -.15F, .15F);
            vy = Math.max(vy, keys.sneak ? 0 : -.15);
        }

        boolean stuck = inside == BlockCodes.POWDER_SNOW;
        if (stuck) {
            // Entity.move scales the movement and then forgets the velocity.
            vx *= .9F;
            vy *= 1.5;
            vz *= .9F;
        }
        double dx = vx, dz = vz;
        if (keys.sneak
                && vy <= 0
                && (p.grounded
                        || modern
                                && fallen < CourseCollision.STEP
                                && w.supported(p.x, p.y, p.z, CourseCollision.STEP - fallen))) {
            while (dx != 0 && !w.supported(p.x + dx, p.y, p.z)) dx = backOff(dx);
            while (dz != 0 && !w.supported(p.x, p.y, p.z + dz)) dz = backOff(dz);
            while ((dx != 0 || dz != 0) && !w.supported(p.x + dx, p.y, p.z + dz)) {
                dx = backOff(dx);
                dz = backOff(dz);
            }
        }
        if (w.shaped) {
            return CourseCollision.move(
                    w,
                    p,
                    vx,
                    vy,
                    vz,
                    dx,
                    dz,
                    sprint,
                    keys,
                    (p.grounded ? friction : 1) * .91F,
                    modern,
                    depth,
                    lava,
                    fallen,
                    stuck);
        }
        double dy = vertical(w, p.x, p.y, p.z, vy);
        if (!Double.isFinite(dy)) return null;
        double y = p.y + dy;
        double mx, mz;
        if (Math.abs(dx) >= Math.abs(dz)) {
            mx = horizontal(w, true, p.x, y, p.z, dx);
            mz = horizontal(w, false, p.x + mx, y, p.z, dz);
        } else {
            mz = horizontal(w, false, p.x, y, p.z, dz);
            mx = horizontal(w, true, p.x, y, p.z + mz, dx);
        }
        if (!Double.isFinite(mx) || !Double.isFinite(mz)) return null;
        double drag = p.grounded ? GROUND_DRAG : AIR_DRAG;
        boolean still = modern && negligible(dx, vy, dz, mx, dy, mz);
        return new State(
                still ? p.x : p.x + mx,
                still ? p.y : y,
                still ? p.z : p.z + mz,
                obstructed(dx, mx, modern) ? 0 : vx * drag,
                afterGravity(dy == vy ? vy : 0),
                obstructed(dz, mz, modern) ? 0 : vz * drag,
                dy != vy && vy < 0,
                sprint,
                profile != EnumProfile.COMPANION_LEGACY
                        && (obstructed(dx, mx, modern) || obstructed(dz, mz, modern))
                        && !(modern && glances(keys, mx, mz)),
                keys.sneak,
                fallDistance(fallen, dy, dy != vy && vy < 0));
    }
}
