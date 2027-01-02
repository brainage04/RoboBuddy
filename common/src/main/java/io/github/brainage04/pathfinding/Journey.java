package io.github.brainage04.pathfinding;

import io.github.brainage04.pathfinding.ActionPlanner.Action;
import io.github.brainage04.pathfinding.ActionPlanner.Node;
import io.github.brainage04.pathfinding.ActionPlanner.Options;
import io.github.brainage04.pathfinding.ActionPlanner.Plan;
import io.github.brainage04.pathfinding.ActionPlanner.Step;
import io.github.brainage04.pathfinding.PlayerMotion.EnumProfile;
import io.github.brainage04.pathfinding.PlayerMotion.Input;
import io.github.brainage04.pathfinding.PlayerMotion.State;
import io.github.brainage04.pathfinding.PlayerMotion.World;
import io.github.brainage04.pathfinding.SectionStore.Window;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Walks one actor to one goal through a SectionStore, in world coordinates. Each tick spends a
 * fixed number of expansions: the route is planned in pieces that end where known terrain does, the
 * next piece is planned while walking, and a block change repairs only the part of the route it
 * broke. Call from the thread that writes the store.
 */
public final class Journey {
    private static final int WIDTH = 96, HEIGHT = 64;
    private static final int MARGIN = 12, LEAD = WIDTH / 2 - 24;

    /** Plan the next piece when this much of the route is left. */
    private static final int LOOKAHEAD = 80 * MoveCosts.TENTHS;

    private static final int PROGRESS = 4; // blocks by which a cut-off search must have got closer
    private static final int KEPT =
            3; // steps still walked toward an old goal while planning to a new one
    private static final int ADRIFT_TICKS = 100,
            STALLED_TICKS = 400,
            MAX_FAILURES = 8,
            MAX_PIECES = 24;

    public enum Status {
        PLANNING,
        MOVING,
        ARRIVED,
        BLOCKED
    }

    /**
     * Observed state, with positions in world coordinates. edited: the last requested edit
     * happened.
     */
    public record Actor(State state, int blocks, int durability, boolean hazard, boolean edited) {}

    /** A block edit. Use or hit face of the against block; (x, y, z) is the block that changes. */
    public record Edit(
            Action action,
            int x,
            int y,
            int z,
            int againstX,
            int againstY,
            int againstZ,
            EditAim.EnumFace face,
            double yaw,
            double pitch) {}

    /** Keys for this tick and an optional edit, as in ActionExecutor.Intent. */
    public record Command(Status status, Input keys, Edit edit) {}

    private final SectionStore store;
    private final Window window;
    private final ActionPlanner planner = new ActionPlanner(WIDTH, HEIGHT, WIDTH);
    private final Options options;
    private final int limit, reach;
    private int slice;
    private int goalX, goalY, goalZ;
    private long tick, epoch;
    private ActionExecutor executor;
    private boolean complete, check, halted;
    private int patience = 600;
    private double tall = PlayerMotion.HEIGHT;
    private boolean settles, settling;

    /** Steps to the closest place found by a search that failed, and the window they refer to. */
    private List<Step> approach = List.of();

    private int approachFrom, approachX, approachY, approachZ;
    private Step requested;
    private Query query;

    /** Start of the piece being planned, with the real inventory. */
    private Node origin;

    /** Nothing leads on from the end of the route, as far as we know. */
    private boolean stranded;

    /** States of the route up to where trace last found it broken. */
    private List<Node> good = List.of();

    private int failures, lastStep, stalled, waited, adrift;

    /** Moves, as world coordinates of start and end, and how often the executor refused each. */
    private final Map<List<Integer>, Integer> refusals = new HashMap<>();

    /** Chunks searched, and pieces walked, since the route last got closer to the goal. */
    private final Set<Long> explored = new HashSet<>();

    private int pieces;
    private long nearest = Long.MAX_VALUE, waitVersion = -1;
    private Command end;
    private long expanded;
    private String trouble = "";
    State local;

    private final class Query {
        final ActionPlanner.Search search;
        final Node root;
        final boolean kit, edges;
        final boolean repair;

        /** False if a block has just changed where this piece was to start. */
        final boolean possible;

        Query(Node from, boolean kit, boolean edges, List<Node> tail) {
            this.kit = kit;
            this.edges = edges;
            repair = !tail.isEmpty();
            search = search(window.cells, edges);
            search.nearest = nearest;
            search.unexplored = column -> !settles && beyond(column);
            root =
                    new Node(
                            from.feet,
                            kit ? from.blocks : 0,
                            kit ? from.hits : 0,
                            from.edits,
                            0,
                            search.root(from.feet, 0, 0).estimate,
                            null,
                            null,
                            from.feet);
            if (repair) search.rejoin(tail);
            possible = search.begin(root);
        }
    }

    /**
     * slice is the number of expansions per tick, limit the most for one piece of the route. A
     * piece that runs out ends at the closest point found, if that is any closer to the goal.
     */
    public Journey(
            SectionStore store,
            Options options,
            int goalX,
            int goalY,
            int goalZ,
            int slice,
            int limit) {
        this(store, options, goalX, goalY, goalZ, 0, slice, limit);
    }

    /**
     * Arrives anywhere within reach cells of the goal, counted along the axes. The goal itself may
     * be solid.
     */
    public Journey(
            SectionStore store,
            Options options,
            int goalX,
            int goalY,
            int goalZ,
            int reach,
            int slice,
            int limit) {
        this.reach = reach;
        this.store = store;
        this.options = options;
        this.goalX = goalX;
        this.goalY = goalY;
        this.goalZ = goalZ;
        this.slice = slice;
        this.limit = limit;
        window = store.new Window(WIDTH, HEIGHT, WIDTH);
    }

    /** Expansions so far, for budgeting and tests. */
    public long expanded() {
        return expanded;
    }

    private ActionPlanner.Search search(byte[] cells, boolean edges) {
        var search =
                planner
                .new Search(
                        cells,
                        goalX - window.x,
                        goalY - window.y,
                        goalZ - window.z,
                        options,
                        edges ? window.frontier : null);
        search.reach = reach;
        search.refused = refused();
        // The ends of the world are not the ends of our knowledge.
        if (window.y <= store.bottom()) search.lowEdge = -1;
        if (window.y + HEIGHT >= store.top()) search.highEdge = HEIGHT;
        return search;
    }

    /** Why the route was last abandoned, for logs; empty if it never was. */
    public String trouble() {
        return trouble;
    }

    World world() {
        return new World(WIDTH, WIDTH, window.cells, true, tall);
    }

    private State local(State p) {
        return shift(p, -window.x, -window.y, -window.z);
    }

    private static State shift(State p, int x, int y, int z) {
        return new State(
                p.x() + x,
                p.y() + y,
                p.z() + z,
                p.vx(),
                p.vy(),
                p.vz(),
                p.grounded(),
                p.previousSprint(),
                p.horizontalCollision(),
                p.previousSneak(),
                p.fallen(),
                p.beneath());
    }

    /**
     * Height of the actor's body, if it is not as tall as a player. Routes keep room for a player.
     */
    public void body(double height) {
        if (height > PlayerMotion.HEIGHT)
            throw new IllegalArgumentException("Taller than a player");
        tall = height;
    }

    /**
     * How many ticks to wait for chunks to load where nothing known leads on. The default is 600.
     */
    public void patience(int ticks) {
        patience = ticks;
    }

    /**
     * Before reporting BLOCKED, walk to the closest place that can be reached, as mobs do, rather
     * than exploring away from the goal for a way around.
     */
    public void settleForNearest() {
        settles = true;
    }

    /** Expansions per tick from now on, for callers that share a budget among several actors. */
    public void slice(int expansions) {
        slice = expansions;
    }

    /** Whether the next tick will spend expansions, as far as is known now. */
    public boolean searching() {
        return end == null && (query != null || executor == null);
    }

    /** Head for another goal, without stopping if on the way already. */
    public void retarget(int x, int y, int z) {
        if (x == goalX
                && y == goalY
                && z == goalZ
                && (end == null || end.status == Status.ARRIVED)
                && !halted) return;
        goalX = x;
        goalY = y;
        goalZ = z;
        end = null;
        explored.clear();
        nearest = Long.MAX_VALUE;
        waitVersion = -1;
        pieces = failures = waited = adrift = 0;
        refusals.clear();
        cut(KEPT);
        complete = halted = settling = false;
    }

    /**
     * Finish the movement in progress, so as not to stop in the middle of a jump, and then arrive.
     */
    public void halt() {
        cut(1);
        complete = halted = true;
        settling = false;
        if (executor == null && end == null) end = new Command(Status.ARRIVED, Input.BRAKE, null);
    }

    // Drop the route after this many more steps, and any search for more of it.
    private void cut(int steps) {
        query = null;
        stranded = false;
        if (executor == null) return;
        int from = executor.completedSteps() + steps;
        if (from < executor.steps().size()) executor.splice(from, List.of());
    }

    public Command tick(Actor actor) {
        if (end != null) return end;
        tick++;
        check |= window.cells != null && window.refresh(query != null);
        if (executor == null) {
            if (query == null) begin(actor);
        } else {
            if (check) inspect(actor);
            if (query == null && !complete) extend(actor);
        }
        if (query != null) advance();
        if (end != null) return end;
        if (executor == null)
            return new Command(Status.PLANNING, adrift > 0 ? regain(actor) : rest(actor), null);

        State p = local = local(actor.state);
        Step edited = actor.edited ? requested : null;
        if (actor.edited) requested = null;
        var intent =
                executor.tick(
                        tick,
                        new ActionExecutor.Observation(
                                tick,
                                epoch,
                                world(),
                                p,
                                actor.blocks,
                                actor.durability,
                                actor.hazard,
                                edited));
        switch (intent.status()) {
            case RUNNING -> {
                if (executor.completedSteps() != lastStep) {
                    lastStep = executor.completedSteps();
                    stalled = 0;
                } else if (++stalled > STALLED_TICKS) {
                    return recover(actor, "no progress");
                }
                return new Command(
                        Status.MOVING, intent.keys(), intent.edit() == null ? null : edit(intent));
            }
            case COMPLETE -> {
                executor = null;
                failures = 0;
                if (complete)
                    return finish(settling ? Status.BLOCKED : Status.ARRIVED, intent.keys());
                // The next piece is late. Wait for it here; its search starts from this cell.
                return new Command(Status.PLANNING, intent.keys(), null);
            }
            default -> {
                refuse();
                return recover(
                        actor,
                        intent.status()
                                + " at step "
                                + executor.steps().get(executor.completedSteps()));
            }
        }
    }

    // Once may be bad luck, such as a push. Twice, and the next route does without this move.
    private void refuse() {
        World w = world();
        int from = executor.source(), to = executor.steps().get(executor.completedSteps()).cell();
        if (to < 0 || to >= w.cells().length) return;
        refusals.merge(
                List.of(
                        window.x + w.x(from),
                        window.y + w.y(from),
                        window.z + w.z(from),
                        window.x + w.x(to),
                        window.y + w.y(to),
                        window.z + w.z(to)),
                1,
                Integer::sum);
    }

    private Set<Long> refused() {
        Set<Long> moves = Set.of();
        for (var entry : refusals.entrySet()) {
            List<Integer> at = entry.getKey();
            int from = window.cell(at.get(0), at.get(1), at.get(2)),
                    to = window.cell(at.get(3), at.get(4), at.get(5));
            if (entry.getValue() < 2 || from < 0 || to < 0) continue;
            if (moves.isEmpty()) moves = new HashSet<>();
            moves.add((long) from * window.cells.length + to);
        }
        return moves;
    }

    private Edit edit(ActionExecutor.Intent intent) {
        requested = intent.edit();
        World w = world();
        int cell = requested.cell(), against = intent.aim().block();
        return new Edit(
                requested.action(),
                window.x + w.x(cell),
                window.y + w.y(cell),
                window.z + w.z(cell),
                window.x + w.x(against),
                window.y + w.y(against),
                window.z + w.z(against),
                intent.aim().face(),
                intent.aim().yaw(),
                intent.aim().pitch());
    }

    private Command finish(Status status, Input keys) {
        end = new Command(status, keys, null);
        return end;
    }

    // Something unforeseen: forget the route, come to rest and plan again from there.
    private Command recover(Actor actor, String reason) {
        trouble = reason;
        settling = false;
        executor = null;
        query = null;
        requested = null;
        waitVersion = -1;
        if (++failures > MAX_FAILURES) return finish(Status.BLOCKED, rest(actor));
        return new Command(Status.PLANNING, rest(actor), null);
    }

    private Input rest(Actor actor) {
        State p = local(actor.state);
        World w = world();
        boolean afloat = w.clear(p) && CourseCollision.waterDepth(w, p) > 0;
        return afloat ? new Input(0, false, true, false, false) : Input.BRAKE;
    }

    // On the edge of a block with nothing below its centre, an actor is in no cell. Creep back onto
    // it.
    private Input regain(Actor actor) {
        State p = local(actor.state);
        World w = world();
        double nearest = Double.MAX_VALUE, toX = 0, toZ = 0;
        for (int dx = -1; p.grounded() && dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = (int) Math.floor(p.x()) + dx, z = (int) Math.floor(p.z()) + dz;
                int cell = w.cell(x, (int) Math.floor(p.y() + 1e-7), z);
                if (cell < 0
                        || !w.holds(cell)
                        || w.suspends(cell)
                        || Math.abs(w.y(cell) + Math.max(0, w.floorHeight(cell)) - p.y()) > 1e-4)
                    continue;
                double distance = Math.hypot(x + .5 - p.x(), z + .5 - p.z());
                if (distance >= nearest) continue;
                nearest = distance;
                toX = x + .5 - p.x();
                toZ = z + .5 - p.z();
            }
        }
        return nearest > 1.2
                ? rest(actor)
                : new Input(Math.toDegrees(Math.atan2(-toX, toZ)), true, false, false, true);
    }

    // Plan from wherever the actor has come to rest.
    private void begin(Actor actor) {
        State p = actor.state;
        place((int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()), null);
        int feet = feet(local(p));
        if (feet < 0) {
            // In the air for now, or somewhere we cannot plan from, such as deep powder snow.
            if (++adrift > ADRIFT_TICKS) {
                trouble = "nowhere to start from";
                finish(Status.BLOCKED, rest(actor));
            }
            return;
        }
        adrift = 0;
        if (waitVersion == window.version()) {
            if (++waited > patience) {
                giveUp("chunks never loaded", rest(actor));
            }
            return;
        }
        start(search(window.cells, false).root(feet, actor.blocks, actor.durability), List.of());
    }

    /** The cell this actor rests in, or -1 while it is still moving through the air. */
    private int feet(State p) {
        World w = world();
        int x = (int) Math.floor(p.x()),
                y = (int) Math.floor(p.y() + 1e-7),
                z = (int) Math.floor(p.z());
        for (int dy = 0; dy >= -1; dy--) { // a swimmer bobs into the cell above the water
            int cell = w.cell(x, y + dy, z);
            if (cell >= 0 && w.holds(cell) && ActionExecutor.at(w, cell, p)) return cell;
        }
        return -1;
    }

    private boolean goalInside() {
        return window.cell(goalX, goalY, goalZ) >= 0 && store.loaded(goalX >> 4, goalZ >> 4);
    }

    // Whether any neighbour of this column lies in a chunk that no earlier piece covered.
    private boolean beyond(int column) {
        int x = window.x + column % WIDTH, z = window.z + column / WIDTH;
        for (int dx = -2; dx <= 2; dx += 2) {
            for (int dz = -2; dz <= 2; dz += 2) {
                if (!explored.contains((long) (x + dx >> 4) << 32 | z + dz >> 4 & 0xFFFFFFFFL))
                    return true;
            }
        }
        return false;
    }

    private void start(Node from, List<Node> tail) {
        origin = from;
        query = new Query(from, false, !goalInside(), tail);
        if (!query.possible) query = null; // the executor will notice, or the way reopens
    }

    private void advance() {
        var search = query.search;
        int before = search.expanded;
        Node found = search.advance(slice);
        expanded += search.expanded - before;
        boolean spent = search.expanded >= limit;
        if (found == null && !spent && !search.exhausted()) return;
        if (found == null
                && spent
                && search.closest.estimate - search.closest.cost
                        <= Math.min(nearest, query.root.estimate)
                                - (long) PROGRESS * search.costs.axisRate) found = search.closest;
        Query done = query;
        query = null;
        if (found == null) {
            retry(done);
            return;
        }
        List<Step> path = new ArrayList<>();
        for (Node n = found; n != search.root; n = n.parent)
            path.addFirst(new Step(n.action, n.cell));
        path.addAll(search.remainder(found));
        if (!done.repair) {
            complete = search.arrives(found.feet);
            long left = found.estimate - found.cost;
            if (left < nearest) explored.clear();
            nearest = Math.min(nearest, left);
            pieces = explored.isEmpty() ? 0 : pieces + 1;
            for (int cx = window.x + 15 >> 4; cx + 1 << 4 <= window.x + WIDTH; cx++) {
                for (int cz = window.z + 15 >> 4; cz + 1 << 4 <= window.z + WIDTH; cz++)
                    explored.add((long) cx << 32 | cz & 0xFFFFFFFFL);
            }
            if (pieces > MAX_PIECES) {
                trouble = "going in circles";
                finish(Status.BLOCKED, Input.BRAKE);
                return;
            }
        }
        if (path.isEmpty()) {
            if (complete) finish(Status.ARRIVED, Input.BRAKE);
            return;
        }
        if (executor == null) {
            executor =
                    new ActionExecutor(
                            new Plan(0, path),
                            done.root.feet,
                            epoch,
                            tick,
                            Long.MAX_VALUE,
                            EnumProfile.MODERN,
                            options.sprint());
            lastStep = stalled = waited = 0;
        } else {
            executor.splice(executor.steps().size(), path);
        }
        check = true; // blocks may have changed while this was being planned
    }

    // Nothing within reach. Try harder: with tools and blocks, then out through unknown terrain.
    private void retry(Query failed) {
        seek(failed);
        if (query != null && !query.possible) query = null;
    }

    private void remember(ActionPlanner.Search search) {
        Node near = search.closest;
        if (!settles || near.estimate - near.cost >= search.root.estimate - search.root.cost) {
            approach = List.of();
            return;
        }
        List<Step> path = new ArrayList<>();
        for (Node n = near; n != search.root; n = n.parent)
            path.addFirst(new Step(n.action, n.cell));
        approach = path;
        approachFrom = search.root.feet;
        approachX = window.x;
        approachY = window.y;
        approachZ = window.z;
    }

    private void giveUp(String reason, Input keys) {
        trouble = reason;
        if (approach.isEmpty()
                || approachX != window.x
                || approachY != window.y
                || approachZ != window.z) {
            finish(Status.BLOCKED, keys);
            return;
        }
        executor =
                new ActionExecutor(
                        new Plan(0, approach),
                        approachFrom,
                        epoch,
                        tick,
                        Long.MAX_VALUE,
                        EnumProfile.MODERN,
                        options.sprint());
        approach = List.of();
        lastStep = stalled = waited = 0;
        complete = settling = check = true;
    }

    private void seek(Query failed) {
        if (failed.repair) {
            complete =
                    false; // give up rejoining; plan the rest afresh from the end of what is good
        } else if (!failed.kit && origin.blocks + origin.hits > 0) {
            query = new Query(origin, true, failed.edges, List.of());
        } else if (!failed.edges) {
            query = new Query(origin, false, true, List.of());
        } else if (executor == null) {
            remember(failed.search);
            if (!window.complete) waitVersion = window.version();
            else giveUp("unreachable", Input.BRAKE);
        } else {
            stranded = true;
        }
    }

    /** Window corner for planning from this block, ahead of it toward the goal. */
    private void place(int x, int y, int z, State actor) {
        int toX = x + Math.clamp((long) goalX - x, -LEAD, LEAD) - WIDTH / 2;
        int toZ = z + Math.clamp((long) goalZ - z, -LEAD, LEAD) - WIDTH / 2;
        int toY = y + Math.clamp((long) goalY - y, -HEIGHT / 4, HEIGHT / 4) - HEIGHT / 2;
        toY = Math.max(store.bottom(), Math.min(store.top() - HEIGHT, toY));
        if (actor != null) {
            toX = Math.clamp(toX, (int) actor.x() - WIDTH + MARGIN, (int) actor.x() - MARGIN);
            toZ = Math.clamp(toZ, (int) actor.z() - WIDTH + MARGIN, (int) actor.z() - MARGIN);
            toY =
                    Math.clamp(
                            toY,
                            (int) actor.y() - HEIGHT + MARGIN,
                            Math.max((int) actor.y() - HEIGHT + MARGIN, (int) actor.y() - MARGIN));
        }
        if (window.cells == null) {
            window.place(toX, toY, toZ);
        } else if (toX != window.x || toY != window.y || toZ != window.z) {
            int shift =
                    window.x - toX + WIDTH * (window.z - toZ) + WIDTH * WIDTH * (window.y - toY);
            if (executor != null) {
                // Every step must stay inside, or its index would mean another cell.
                World w = world();
                for (Step step : executor.steps()) {
                    int c = step.cell();
                    if (c < 0 || c >= w.cells().length) continue;
                    int sx = window.x + w.x(c) - toX,
                            sy = window.y + w.y(c) - toY,
                            sz = window.z + w.z(c) - toZ;
                    boolean ahead = executor.steps().indexOf(step) >= executor.completedSteps();
                    if (ahead
                            && (sx < 2
                                    || sz < 2
                                    || sx >= WIDTH - 2
                                    || sz >= WIDTH - 2
                                    || sy < 2
                                    || sy >= HEIGHT - 3)) return;
                }
                executor.rebase(shift, ++epoch);
                if (requested != null)
                    requested = new Step(requested.action(), requested.cell() + shift);
            }
            window.place(toX, toY, toZ);
        }
    }

    // Plan on from the end of the route once it is near.
    private void extend(Actor actor) {
        if (stranded) return;
        List<Node> nodes = trace(actor, new int[1]);
        if (nodes == null) return;
        Node last = nodes.getLast();
        if (last.cost > LOOKAHEAD) return;
        World w = world();
        place(
                window.x + w.x(last.feet),
                window.y + w.y(last.feet),
                window.z + w.z(last.feet),
                actor.state);
        nodes = trace(actor, new int[1]); // in the coordinates of the moved window
        if (nodes == null) return;
        start(nodes.getLast(), List.of());
    }

    /**
     * States at the end of the step in progress and of every later one, or null if one of them is
     * no longer possible; broken then receives its index.
     */
    private List<Node> trace(Actor actor, int[] broken) {
        var search = search(window.cells, false);
        List<Step> steps = executor.steps();
        int i = executor.completedSteps();
        Node n = search.root(executor.source(), actor.blocks, actor.durability);
        List<Node> nodes = new ArrayList<>();
        if (i < steps.size()) {
            Node next = search.follow(n, steps.get(i));
            // The step in progress answers to the executor, not to us.
            n = next != null ? next : assume(search, n, steps.get(i), actor);
            i++;
        }
        nodes.add(n);
        for (; i < steps.size(); i++) {
            n = search.follow(n, steps.get(i));
            if (n == null) {
                broken[0] = i;
                good = nodes;
                return null;
            }
            nodes.add(n);
        }
        return nodes;
    }

    private Node assume(ActionPlanner.Search search, Node from, Step step, Actor actor) {
        int feet =
                switch (step.action()) {
                    case MINE, PLACE, OPEN, CLOSE -> from.feet;
                    case PILLAR -> step.cell() + WIDTH * WIDTH;
                    default -> step.cell();
                };
        return search.root(feet, actor.blocks, actor.durability);
    }

    // Blocks changed. Keep what still works, and look for a way back onto the rest of the route.
    private void inspect(Actor actor) {
        check = stranded = false;
        int[] broken = new int[1];
        if (trace(actor, broken) != null) return;
        int from = broken[0];
        List<Step> steps = executor.steps();
        Node last = good.getLast();
        var search = search(window.cells, false);
        List<Node> tail = new ArrayList<>();
        Node n = last;
        for (int i = from; i < steps.size(); i++) {
            Step step = steps.get(i);
            Node next = i == from ? null : search.follow(n, step);
            if (next == null) {
                // Later parts are usable only from a pose we can name: the end of a movement.
                tail.clear();
                if (!ActionExecutor.moves(step.action())) {
                    n = null;
                    break;
                }
                next =
                        new Node(
                                step.cell(),
                                0,
                                0,
                                last.edits,
                                0,
                                search.root(step.cell(), 0, 0).estimate,
                                null,
                                step.action(),
                                step.cell());
            }
            n = next;
            tail.add(n);
        }
        if (n == null) tail.clear();
        executor.splice(from, List.of());
        query = null;
        if (halted) return;
        if (tail.isEmpty()) complete = settling = false;
        else start(last, tail);
    }
}
