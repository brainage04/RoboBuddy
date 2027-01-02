package io.github.brainage04.pathfinding;

import static io.github.brainage04.pathfinding.ActionPlanner.Action.*;
import static io.github.brainage04.pathfinding.PlayerMotion.*;

import io.github.brainage04.pathfinding.ActionPlanner.Action;
import io.github.brainage04.pathfinding.ActionPlanner.Plan;
import io.github.brainage04.pathfinding.ActionPlanner.Step;
import java.util.ArrayList;
import java.util.List;

/**
 * One shadow controller per plan. Never changes the world, player or inventory. Feed one fresh
 * observation per tick in fixed snapshot coordinates. A predicted state is used only for safety
 * checks, never as evidence that a movement or edit happened. Terminal results are latched.
 */
public final class ActionExecutor {
    private static final int PREVIEW_TICKS = 32;
    // Long enough to fall MAX_PLUNGE blocks into deep water and resurface.
    private static final int SUSPENDED_PREVIEW_TICKS = 160;
    private static final int RUN_UP_TICKS = 6;
    private static final Input PILLAR_JUMP = new Input(0, false, true, false, false);
    private static final double CENTER_TOLERANCE = 0.12;
    private static final double STOP_SPEED = 0.02;
    private static final double COAST_TOLERANCE = 0.045;
    private static final double SLOW_ZONE = 0.21;
    private static final double BRIDGE_OFFSET = 0.62;
    private static final double GROUND_COAST = 1 / (1 - GROUND_DRAG);
    private static final double ICE_LINE = 4;
    private static final double WATER_COAST = 1 / (1 - 0.8), LAVA_COAST = 1 / (1 - 0.5);
    // Sprint pushes carry 0.28 blocks. Closer than this they overshoot the target.
    private static final double RUN_ZONE = 0.5;
    private static final double TREAD_HIGH = 1.25;
    private static final double SUSPENDED_TOLERANCE = 0.2, SUSPENDED_SPEED = 0.08;
    // Stay above a ledge while crossing from a ladder, which drops an idle actor 0.15 per tick.
    private static final double LEDGE_MARGIN = 0.25, BOB = 0.05;
    // Between two stairs that face away from each other the actor dips half a block.
    private static final double STAIR_DIP = 0.6;
    private static final double LADDER_CLEARANCE = 0.1;
    private static final Input TREAD = new Input(0, false, true, false, false);

    public enum EnumStatus {
        RUNNING,
        COMPLETE,
        STALE,
        HAZARD,
        DEADLINE,
        REJECTED
    }

    /**
     * Epoch identifies the plan's world/origin and actor, not its mutable block contents. ownEdit
     * is the actor's observed MINE, PLACE, OPEN or CLOSE since the preceding sample (also PLACE for
     * pillaring), or null. Inventory fields are observed remaining usable resources. Hazard
     * includes external vetoes such as damage, other entities and unsupported movement modes.
     */
    public record Observation(
            long tick,
            long epoch,
            World world,
            State actor,
            int blocks,
            int durability,
            boolean hazard,
            Step ownEdit) {}

    /**
     * edit=null releases attack/use. MINE holds attack; PLACE, OPEN and CLOSE pulse use once
     * against aim.block and aim.face. Input yaw is in degrees; when not moving or aiming, preserve
     * current look.
     */
    public record Intent(EnumStatus status, Input keys, Step edit, EditAim aim) {}

    private List<Step> steps;
    private final EnumProfile profile;
    private final boolean sprint;
    private final long deadline;
    private long epoch;
    private long nextTick;
    private int source, index;
    private boolean started, approaching, launched, issued, confirmed, releaseSneak, sneaked;
    private Intent terminal;

    /** firstTick inclusive, deadline exclusive. An unreachable plan is not a successful no-op. */
    public ActionExecutor(Plan plan, int start, long epoch, long firstTick, long deadline) {
        this(plan, start, epoch, firstTick, deadline, EnumProfile.MODERN, false);
    }

    /**
     * sprint runs between steps; pass the value used in ActionPlanner.Options. GAP always sprints.
     */
    public ActionExecutor(
            Plan plan,
            int start,
            long epoch,
            long firstTick,
            long deadline,
            EnumProfile profile,
            boolean sprint) {
        this.profile = profile;
        this.sprint = sprint;
        this.steps = plan.steps();
        this.source = start;
        this.epoch = epoch;
        this.nextTick = firstTick;
        this.deadline = deadline;
        if (plan.cost() < 0) stop(EnumStatus.REJECTED);
    }

    public int completedSteps() {
        return index;
    }

    /** Replace every step from this one on. The step in progress cannot be changed. */
    void splice(int from, List<Step> tail) {
        if (from <= index || from > steps.size())
            throw new IllegalArgumentException("Step already begun");
        var spliced = new ArrayList<>(steps.subList(0, from));
        spliced.addAll(tail);
        steps = List.copyOf(spliced);
    }

    /** Continue in a snapshot of the same size whose cell indices all differ by this much. */
    void rebase(int shift, long newEpoch) {
        steps = steps.stream().map(s -> new Step(s.action(), s.cell() + shift)).toList();
        source += shift;
        epoch = newEpoch;
    }

    List<Step> steps() {
        return steps;
    }

    int source() {
        return source;
    }

    /** Whether the step in progress is a door or block edit that has already been requested. */
    boolean editing() {
        return issued;
    }

    private Intent stop(EnumStatus reason) {
        return stop(reason, Input.BRAKE);
    }

    private Intent stop(EnumStatus reason, Input keys) {
        terminal = new Intent(reason, keys, null, null);
        return terminal;
    }

    public Intent tick(long now, Observation obs) {
        if (terminal != null) return terminal;
        if (now >= deadline) return stop(EnumStatus.DEADLINE);
        if (now != nextTick || obs.tick != now || obs.epoch != epoch) return stop(EnumStatus.STALE);
        nextTick++;
        World w = obs.world;
        State p = obs.actor;
        if (obs.hazard || !w.clear(p)) return stop(EnumStatus.HAZARD);
        if (!started && (!w.holds(source) || !at(w, source, p))) return stop(EnumStatus.STALE);
        if (obs.ownEdit != null && !issued) return stop(EnumStatus.STALE);
        if (index == steps.size()) return stop(EnumStatus.COMPLETE);
        Step step = steps.get(index);
        int cell = step.cell();
        if (cell < 0 || cell >= w.cells().length) return stop(EnumStatus.STALE);
        started = true;
        Intent result =
                switch (step.action()) {
                    case WALK, DROP, JUMP, GAP, SWIM, CLIMB -> move(w, p, cell, step.action());
                    case OPEN, CLOSE -> use(obs, step);
                    case MINE, PLACE, PILLAR -> {
                        Intent intent = edit(obs, step);
                        // Launch clearance is not a lease on the rest of an ascent. Validate each
                        // airborne sweep even while waiting for or after receiving the edit event.
                        if (!p.grounded()
                                && intent.status == EnumStatus.RUNNING
                                && simulate(w, p, intent.keys) == null) {
                            yield stop(EnumStatus.HAZARD);
                        }
                        yield intent;
                    }
                };
        sneaked = result.keys.sneak();
        return result;
    }

    private void arrive(int feet) {
        source = feet;
        index++;
        approaching = launched = issued = confirmed = started = releaseSneak = false;
    }

    private Intent advance(World w, int feet) {
        arrive(feet);
        boolean afloat = w.fluid(feet);
        // Keep treading water or gripping the ladder until the next step or plan takes over.
        Input keys = afloat ? TREAD : w.grip(feet) >= 0 ? Input.BRAKE : Input.COAST;
        if (index < steps.size()) return drive(keys);
        return stop(EnumStatus.COMPLETE, afloat ? TREAD : Input.BRAKE);
    }

    private static Intent drive(Input keys) {
        return new Intent(EnumStatus.RUNNING, keys, null, null);
    }

    private static boolean atSource(World w, int feet, State p) {
        return p.grounded()
                && Math.abs(height(w, feet) - p.y()) < EPSILON
                && (int) Math.floor(p.x()) == w.x(feet)
                && (int) Math.floor(p.z()) == w.z(feet);
    }

    /** Feet height at rest in this cell, or nominally on its ladder or in its water. */
    private static double height(World w, int feet) {
        return w.y(feet) + (w.suspends(feet) ? 0 : Math.max(0, w.floorHeight(feet)));
    }

    static boolean at(World w, int feet, State p) {
        if (!w.suspends(feet)) return atSource(w, feet, p);
        boolean water = w.fluid(feet);
        double height = p.y() - w.y(feet);
        return (int) Math.floor(p.x()) == w.x(feet)
                && (int) Math.floor(p.z()) == w.z(feet)
                && height >= (water ? TREAD_LOW : -EPSILON)
                && height < (water ? TREAD_HIGH : 1);
    }

    // About to land on this floor, so there is no need to wait for the landing.
    private static boolean above(World w, int feet, State p) {
        double drop = p.y() - height(w, feet);
        return !w.suspends(feet)
                && drop >= 0
                && drop < 1
                && (int) Math.floor(p.x()) == w.x(feet)
                && (int) Math.floor(p.z()) == w.z(feet);
    }

    private static boolean arrived(World w, int feet, State p) {
        if (!w.suspends(feet)) return settled(w, feet, p);
        return at(w, feet, p)
                && Math.abs(p.vy()) <= TREAD_SPEED // not merely splashing through
                && hovers(w, feet, p);
    }

    private static boolean hovers(World w, int feet, State p) {
        return Math.hypot(p.vx(), p.vz()) <= SUSPENDED_SPEED
                && Math.hypot(w.x(feet) + 0.5 - p.x(), w.z(feet) + 0.5 - p.z())
                        <= SUSPENDED_TOLERANCE;
    }

    private static boolean settled(World w, int feet, State p) {
        return atSource(w, feet, p) && centered(p, w.x(feet) + 0.5, w.z(feet) + 0.5);
    }

    private static boolean centered(State p, double x, double z) {
        return Math.hypot(x - p.x(), z - p.z()) <= CENTER_TOLERANCE
                && Math.hypot(p.vx(), p.vz()) <= STOP_SPEED;
    }

    static boolean moves(Action action) {
        return switch (action) {
            case OPEN, CLOSE, MINE, PLACE, PILLAR -> false;
            default -> true;
        };
    }

    private static boolean pulses(World w, int from, Action action) {
        return (action == GAP || action == JUMP) && !w.suspends(from);
    }

    private static boolean overPit(World w, int from, int to) {
        int span = Math.max(Math.abs(w.x(to) - w.x(from)), Math.abs(w.z(to) - w.z(from)));
        int stride = (to - from) / span;
        for (int cell = from + stride; cell != to; cell += stride) {
            if (w.cells()[cell - w.layer()] != ActionPlanner.AIR) return false;
        }
        return true;
    }

    private Intent move(World w, State p, int target, Action action) {
        if (!w.holds(target)) return stop(EnumStatus.HAZARD);
        if (p.y() < lowest(w, source, target)) return stop(EnumStatus.HAZARD);
        // Keep momentum: start the next movement as soon as it is safe from this cell.
        if (index + 1 < steps.size() && !(sneaked && p.grounded())) {
            Step next = steps.get(index + 1);
            int cell = next.cell();
            if ((at(w, target, p) || above(w, target, p) && !pulses(w, target, next.action()))
                    && moves(next.action())
                    && cell >= 0
                    && cell < w.cells().length
                    && w.holds(cell)
                    && (next.action() != GAP || overPit(w, target, cell))) {
                Input keys = launch(w, p, target, cell, next.action(), false);
                if (keys != null) {
                    arrive(target);
                    started = true;
                    return go(keys, pulses(w, target, next.action()));
                }
            }
        }
        if (arrived(w, target, p)) return advance(w, target);
        boolean pulse = !launched && pulses(w, source, action);
        if (pulse && !approaching && !settled(w, source, p)) {
            releaseSneak = true;
            return center(w, p, source);
        }
        if (action == GAP && !overPit(w, source, target)) return stop(EnumStatus.STALE);
        // The client still applies the previous crouch to the first forward input after
        // creeping. Release it on solid ground, then recheck the observed launch pose.
        if (pulse && releaseSneak) {
            releaseSneak = false;
            return grounded(w, p, Input.COAST);
        }
        Input keys = launch(w, p, source, target, action, launched);
        if (keys != null) return go(keys, pulse);
        if (approaching && atSource(w, source, p)) {
            approaching = false;
            releaseSneak = true;
            return center(w, p, source);
        }
        return stop(EnumStatus.HAZARD);
    }

    private Intent go(Input keys, boolean pulse) {
        if (pulse) {
            launched = keys.jump();
            approaching = !launched;
        }
        return drive(keys);
    }

    // A plunge has no lower bound: the surface pushes the actor back up.
    private static double lowest(World w, int from, int to) {
        if (w.fluid(from) || w.fluid(to)) {
            return Double.NEGATIVE_INFINITY;
        }
        return Math.min(height(w, from), height(w, to))
                - (w.suspends(from) || w.suspends(to) ? 1 : STAIR_DIP);
    }

    // Ice takes long to stop on, and water and snow long to cross.
    private static boolean quick(World w, int feet) {
        return !w.shaped()
                || BlockCodes.normal(underfoot(w, feet)) && !BlockCodes.wade(w.code(feet));
    }

    private static int underfoot(World w, int feet) {
        return w.code(w.floorHeight(feet) > 0 ? feet : feet - w.layer());
    }

    private static double groundCoast(int floor) {
        return 1 / (1 - BlockCodes.friction(floor) * AIR_DRAG * BlockCodes.speedFactor(floor));
    }

    /** First input of the earliest safe takeoff, or of the only policy when no jump is pending. */
    private Input launch(World w, State p, int from, int to, Action action, boolean launched) {
        if (launched || !pulses(w, from, action)) return rollout(w, p, from, to, action, -1);
        for (int delay = 0; delay <= RUN_UP_TICKS; delay++) {
            Input keys = rollout(w, p, from, to, action, delay);
            if (keys != null) return keys;
        }
        return null;
    }

    /** The next state, or null if it is unknown or burns an actor that was not burning already. */
    private State simulate(World w, State p, Input keys) {
        State next = PlayerMotion.tick(w, p, keys, profile);
        return next != null
                        && w.shaped()
                        && CourseCollision.burns(w, next)
                        && !CourseCollision.burns(w, p)
                ? null
                : next;
    }

    // Roll out the feedback policy through landing and braking from the actual observation.
    // Missing terrain, excessive momentum or an unsafe landing veto even the first key press.
    private Input rollout(World w, State p, int from, int to, Action action, int takeoff) {
        boolean dry = !w.suspends(from) && !w.suspends(to) && quick(w, from) && quick(w, to);
        int limit =
                dry && Math.abs(height(w, from) - height(w, to)) <= 1.25
                        ? PREVIEW_TICKS
                        : SUSPENDED_PREVIEW_TICKS;
        double lowest = lowest(w, from, to);
        Input first = null;
        for (int i = 0; i < limit; i++) {
            if (i <= takeoff && !p.grounded()) return null;
            Input keys = steer(w, p, to, action, i == takeoff, i < takeoff);
            if (i == 0) first = keys;
            p = simulate(w, p, keys);
            if (p == null || p.y() < lowest) return null;
            if (i >= takeoff && arrived(w, to, p)) return first;
        }
        return null;
    }

    // Distance a unit of stored momentum carries before friction stops the player. Include
    // airborne ticks through landing: horizontal drag uses the PRE-move grounded flag.
    private double coast(World w, State p, double landingY, int target) {
        if (p.grounded()) {
            return !w.shaped()
                    ? GROUND_COAST
                    : groundCoast(
                            p.beneath() >= 0
                                    ? p.beneath()
                                    : CourseCollision.beneath(w, p.x(), p.y(), p.z(), true, 0, 0));
        }
        double y = p.y(), vy = p.vy(), scale = 1, distance = 0;
        for (int i = 0; i < PREVIEW_TICKS; i++) {
            vy = profile.trim(vy);
            y += vy;
            distance += scale;
            scale *= AIR_DRAG;
            if (vy < 0 && y <= landingY) break;
            vy = afterGravity(vy);
        }
        return distance
                + scale
                        * (!w.shaped() || w.suspends(target)
                                ? GROUND_COAST
                                : groundCoast(underfoot(w, target)));
    }

    /**
     * Keys toward the target cell. LocalPlayer keeps sprinting while forward is held, whatever the
     * sprint key does, so every forward input states the sprint the client will really have.
     */
    private Input steer(
            World w, State p, int target, Action action, boolean jump, boolean approach) {
        double y = height(w, target);
        boolean water = w.shaped() && CourseCollision.waterDepth(w, p) > 0;
        boolean lava =
                w.shaped()
                        && !water
                        && CourseCollision.fluid(w, p.x(), p.y(), p.z(), true, null) > 0;
        double carry = water ? WATER_COAST : lava ? LAVA_COAST : coast(w, p, y, target);
        double dx = w.x(target) + 0.5 - p.x() - carry * p.vx();
        double dz = w.z(target) + 0.5 - p.z() - carry * p.vz();
        int grip = w.grip(target);
        boolean gripped = grip >= 0;
        if (gripped) {
            // From the centre only 1/80 block separates the actor from the top of the ladder.
            switch (grip) {
                case 0 -> dz -= LADDER_CLEARANCE;
                case 1 -> dx += LADDER_CLEARANCE;
                case 2 -> dz += LADDER_CLEARANCE;
                default -> dx -= LADDER_CLEARANCE;
            }
        }
        // Line up early on ice: an opening beside a door or trapdoor is barely wider than the
        // actor.
        if (w.shaped()
                && p.grounded()
                && !atSource(w, target, p)
                && BlockCodes.friction(p.beneath() < 0 ? 0 : p.beneath()) > .6F) {
            if (Math.abs(dx) < .35 * Math.abs(dz)) dx *= ICE_LINE;
            else if (Math.abs(dz) < .35 * Math.abs(dx)) dz *= ICE_LINE;
        }
        double error = Math.hypot(dx, dz), yaw = Math.toDegrees(Math.atan2(-dx, dz));
        boolean push = error >= COAST_TOLERANCE;
        // Sprint-swimming is a different pose and is not modeled. Releasing forward ends a sprint.
        if (water || lava) {
            // Wade with both feet on the ground; otherwise hold jump to stay up.
            boolean rise =
                    lava || action == JUMP || w.suspends(target) || !p.grounded() && y > p.y();
            return new Input(yaw, push && !p.previousSprint(), rise, false, false);
        }
        if (w.shaped() && CourseCollision.climbable(w, p.x(), p.y(), p.z())) {
            // Crouching stops at the edge of a nearby floor, so bob up and down until centred.
            boolean hold = gripped && p.y() >= y && p.y() < y + 1 && hovers(w, target, p);
            boolean rise =
                    !hold
                            && (p.grounded()
                                    ? p.y() < y
                                    : p.y() < y + (gripped ? BOB : LEDGE_MARGIN));
            return new Input(yaw, push, rise, push && p.previousSprint(), hold);
        }
        if (action == CLIMB && p.grounded() && p.y() < y)
            return new Input(yaw, push, true, false, false);
        if (approach && action == JUMP && p.previousSprint()) return Input.COAST;
        // Creep only inside the target cell: braking before its edge would break every handoff.
        boolean slow = !jump && error < SLOW_ZONE && atSource(w, target, p);
        // A new crouch slows the next tick, not this one. Do not push at full speed meanwhile.
        if (slow && !p.previousSneak()) return Input.BRAKE;
        if (!jump && !approach && !push) return slow ? Input.BRAKE : Input.COAST;
        boolean run =
                p.previousSprint()
                        || (jump || approach) && action == GAP
                        || sprint
                                && !slow
                                && error > RUN_ZONE
                                && !w.suspends(target)
                                && action != JUMP;
        return new Input(yaw, true, jump, run, slow);
    }

    private Input sneak(World w, State p, double x, double y, double z) {
        double carry = coast(w, p, y, source);
        double dx = x - p.x() - carry * p.vx(), dz = z - p.z() - carry * p.vz();
        if (Math.hypot(dx, dz) < COAST_TOLERANCE) return Input.BRAKE;
        return new Input(Math.toDegrees(Math.atan2(-dx, dz)), true, false, false, true);
    }

    private Intent center(World w, State p, int feet) {
        return creep(w, p, w.x(feet) + 0.5, w.z(feet) + 0.5);
    }

    private Intent creep(World w, State p, double x, double z) {
        if (!p.grounded()) return stop(EnumStatus.HAZARD);
        return grounded(w, p, sneak(w, p, x, height(w, source), z));
    }

    private Intent grounded(World w, State p, Input keys) {
        State next = simulate(w, p, keys);
        if (next == null || !next.grounded()) return stop(EnumStatus.HAZARD);
        return drive(keys);
    }

    // A placement must have a real window above the cube. Check the entire ascent including
    // the tenth of a block where the player's head can enter the fourth layer.
    private boolean pillarClear(World w, State p) {
        boolean window = false;
        for (int i = 0; i < PREVIEW_TICKS; i++) {
            p = simulate(w, p, i == 0 ? PILLAR_JUMP : Input.COAST);
            if (p == null || !centered(p, w.x(source) + 0.5, w.z(source) + 0.5)) return false;
            if (p.vy() <= 0) return window;
            if (p.y() >= w.y(source) + 1) window = true;
        }
        return false;
    }

    private Intent use(Observation obs, Step step) {
        World w = obs.world;
        State p = obs.actor;
        int cell = step.cell(), code = w.code(cell);
        boolean open = step.action() == OPEN;
        if (w.suspends(source) || !w.holds(source) || !p.grounded()) return stop(EnumStatus.HAZARD);
        if (!BlockCodes.usable(code)) return stop(EnumStatus.STALE);
        if (obs.ownEdit != null && !obs.ownEdit.equals(step)) return stop(EnumStatus.STALE);
        // Somebody else may have left it as we want it. Using it again would undo that.
        if (BlockCodes.open(code) == open) return advance(w, source);
        if (issued) return drive(Input.BRAKE);
        if (!settled(w, source, p)) return center(w, p, source);
        // A sneaking actor uses the held item instead.
        if (sneaked) return drive(Input.COAST);
        EditAim aim = EditAim.use(w, p, cell);
        return aim == null ? stop(EnumStatus.REJECTED) : interact(step, aim, false);
    }

    private Intent edit(Observation obs, Step step) {
        World w = obs.world;
        State p = obs.actor;
        int cell = step.cell();
        boolean mine = step.action() == MINE, pillar = step.action() == PILLAR;
        byte value = w.cells()[cell];
        if (obs.ownEdit != null) {
            if (confirmed
                    || obs.ownEdit.cell() != cell
                    || obs.ownEdit.action() != (mine ? MINE : PLACE)) {
                return stop(EnumStatus.STALE);
            }
            confirmed = true;
        }
        if (confirmed) {
            int feet = pillar ? cell + w.layer() : source;
            if (value != (mine ? ActionPlanner.AIR : ActionPlanner.CUBE) || !w.stance(feet)) {
                return stop(EnumStatus.STALE);
            }
            if (settled(w, feet, p)) return advance(w, feet);
            if (pillar && !p.grounded() && p.y() >= w.y(feet)) return drive(Input.COAST);
            return center(w, p, feet);
        }
        if (value != (mine ? ActionPlanner.CUBE : ActionPlanner.AIR)) return stop(EnumStatus.STALE);
        if (!w.stance(source) || (!pillar && !p.grounded())) return stop(EnumStatus.HAZARD);
        if (issued && !mine) {
            if (pillar && p.y() < w.y(cell) + 1) return stop(EnumStatus.REJECTED);
            return drive(pillar ? Input.COAST : Input.BRAKE);
        }
        if ((mine ? obs.durability : obs.blocks) <= 0) return stop(EnumStatus.REJECTED);
        if (pillar) {
            if (!launched) {
                if (!settled(w, source, p)) return center(w, p, source);
                if (cell != source || !pillarClear(w, p)) {
                    return stop(EnumStatus.HAZARD);
                }
                launched = true;
                return drive(PILLAR_JUMP);
            }
            if (p.grounded() || p.vy() <= 0) return stop(EnumStatus.REJECTED);
            if (p.y() < w.y(cell) + 1) return drive(Input.COAST);
        } else if (!mine && w.y(cell) < w.y(source)) {
            // A far-side anchor may already be in sight, avoiding the edge entirely.
            if (settled(w, source, p)) {
                EditAim aim = EditAim.find(w, p, cell, false, true);
                if (aim != null) return interact(step, aim, true);
            }
            // To see the side of our own support we must sneak just past its edge.
            double x = w.x(source) + 0.5 + BRIDGE_OFFSET * (w.x(cell) - w.x(source));
            double z = w.z(source) + 0.5 + BRIDGE_OFFSET * (w.z(cell) - w.z(source));
            if (!centered(p, x, z)) return creep(w, p, x, z);
        } else if (!settled(w, source, p)) {
            return center(w, p, source);
        }
        boolean sneak = !mine && !pillar;
        EditAim aim = EditAim.find(w, p, cell, mine, sneak);
        if (aim == null) return stop(EnumStatus.REJECTED);
        return interact(pillar ? new Step(PLACE, cell) : step, aim, sneak);
    }

    private Intent interact(Step edit, EditAim aim, boolean sneak) {
        issued = true;
        return new Intent(
                EnumStatus.RUNNING, new Input(aim.yaw(), false, false, false, sneak), edit, aim);
    }
}
