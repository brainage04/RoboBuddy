package io.github.brainage04.pathfinding;

import static io.github.brainage04.pathfinding.BlockCodes.door;
import static io.github.brainage04.pathfinding.BlockCodes.ladder;
import static io.github.brainage04.pathfinding.BlockCodes.solid;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Exact weighted search over BlockCodes shapes, ladders and still water surfaces. Costs are tenths
 * of a tick (MoveCosts). This plans intentions; it never drives player input.
 */
public final class ActionPlanner {
    /**
     * WALK needs no jump, so it includes stairs and slabs. JUMP rises about one block (also out of
     * water or off a ladder), DROP falls, GAP is a level sprint jump, SWIM stays on the surface and
     * CLIMB moves one ladder cell. OPEN and CLOSE use a door, fence gate or trapdoor.
     */
    public enum Action {
        WALK,
        JUMP,
        DROP,
        GAP,
        SWIM,
        CLIMB,
        OPEN,
        CLOSE,
        MINE,
        PLACE,
        PILLAR
    }

    /** Destination feet for movement; affected block for an edit. The lower half of a door. */
    public record Step(Action action, int cell) {}

    public record Plan(int cost, List<Step> steps) {}

    /**
     * What this actor can do. Sprint enables sprint costs and GAP, so the actor needs more than six
     * food points. maxFall is the deepest dry landing; three is the deepest without damage.
     * breakTicks is the time to mine one CUBE with the tool in hand, including the break delay.
     */
    public record Options(boolean sprint, int maxFall, int breakTicks) {
        public static final Options WALKING = new Options(false, 3, 12);
        public static final Options SPRINTING = new Options(true, 3, 12);

        public Options {
            if (maxFall < 1 || maxFall > MoveCosts.MAX_PLUNGE || breakTicks < 1) {
                throw new IllegalArgumentException(
                        "Expected a fall of 1-"
                                + MoveCosts.MAX_PLUNGE
                                + " blocks and a positive break time");
            }
        }

        MoveCosts costs() {
            return sprint ? MoveCosts.SPRINTING : MoveCosts.WALKING;
        }
    }

    private static final Plan NONE = new Plan(-1, List.of());
    static final byte AIR = 0, CUBE = 1, FIXED = 3, WATER = BlockCodes.WATER, UNKNOWN = 2;
    // Sixteenths of a block: standing height 1.8, step height 0.6, and the highest floor a jump of
    // 1.25 reaches with a margin.
    private static final int EDGE = 3; // cells from the top or bottom of a snapshot
    private static final int BODY = 29, STEP = 9, RISE = 19;
    // Beyond 2.5 blocks powder snow catches a falling actor instead of letting it sink.
    private static final int SOFT_FALL = 40;
    // Knuth multiplicative hashing: odd integer near 2^32 times the golden ratio's fraction.
    private static final int HASH_MULTIPLIER = 0x9e3779b9;
    private final int width, depth, layer, size;

    public ActionPlanner(int width, int height, int depth) {
        if (width <= 0
                || height <= 0
                || depth <= 0
                || (long) width * depth > Integer.MAX_VALUE / height) {
            throw new IllegalArgumentException(
                    "Expected positive dimensions fitting one cell array");
        }
        this.width = width;
        this.depth = depth;
        layer = width * depth;
        size = layer * height;
    }

    // Only air and breakable cubes change, always by toggling. The sorted symmetric difference
    // from the snapshot is a canonical key, independent of the order in which blocks were edited.
    private static final class Edits {
        static final Edits EMPTY = new Edits(new int[0]);
        final int[] changed;
        final int hash;

        Edits(int[] changed) {
            this.changed = changed;
            hash = Arrays.hashCode(changed);
        }

        Edits toggle(int p) {
            int i = Arrays.binarySearch(changed, p);
            if (i >= 0 && changed.length == 1) return EMPTY;
            boolean add = i < 0;
            if (add) i = ~i;
            int[] next = new int[changed.length + (add ? 1 : -1)];
            System.arraycopy(changed, 0, next, 0, i);
            if (add) next[i] = p;
            int tail = changed.length - i - (add ? 0 : 1);
            System.arraycopy(changed, changed.length - tail, next, next.length - tail, tail);
            return new Edits(next);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object o) {
            return this == o || o instanceof Edits e && Arrays.equals(changed, e.changed);
        }
    }

    // The queue node is also the sparse lookup key. A better path replaces the table entry,
    // never the parent chain of an already enqueued child.
    static final class Node {
        final int feet, blocks, hits;
        final Edits edits;
        final long cost, estimate;
        final Node parent;
        final Action action;
        final int cell;
        boolean superseded;

        Node(
                int feet,
                int blocks,
                int hits,
                Edits edits,
                long cost,
                long estimate,
                Node parent,
                Action action,
                int cell) {
            this.feet = feet;
            this.blocks = blocks;
            this.hits = hits;
            this.edits = edits;
            this.cost = cost;
            this.estimate = estimate;
            this.parent = parent;
            this.action = action;
            this.cell = cell;
        }

        Plan result() {
            int length = 0;
            for (Node n = this; n.parent != null; n = n.parent) length++;
            Step[] path = new Step[length];
            for (Node n = this; n.parent != null; n = n.parent)
                path[--length] = new Step(n.action, n.cell);
            return new Plan(Math.toIntExact(cost), List.of(path));
        }
    }

    public Plan route(
            byte[] cells, int start, int goal, int blocks, int durability, int maxExpanded) {
        return route(cells, start, goal, blocks, durability, maxExpanded, Options.WALKING);
    }

    /**
     * Index x + width*(z + depth*y), one BlockCodes value per cell. Encode unmodeled and unloaded
     * blocks as unknown. A snapshot with anything but air and full blocks needs a shaped World to
     * execute. Do not mutate the snapshot during the call. A budget cutoff never returns a
     * speculative path. The executor checks each trajectory before takeoff.
     */
    public Plan route(
            byte[] cells,
            int start,
            int goal,
            int blocks,
            int durability,
            int maxExpanded,
            Options options) {
        if (cells.length != size) throw new IllegalArgumentException("Snapshot size mismatch");
        if (goal < layer
                || goal >= size - layer
                || start < layer
                || start >= size - layer
                || blocks < 0
                || durability < 0
                || maxExpanded < 0) return NONE;
        Search search =
                new Search(cells, goal % width, goal / layer, goal % layer / width, options, null);
        if (!search.begin(search.root(start, blocks, durability))) return NONE;
        Node end = search.advance(maxExpanded);
        return end == null ? NONE : end.result();
    }

    private static final Comparator<Node> ORDER =
            (a, b) -> {
                int byEstimate = Long.compare(a.estimate, b.estimate);
                return byEstimate != 0 ? byEstimate : Long.compare(b.cost, a.cost);
            };

    // No deletions within a search. Probe by value so a rejected successor allocates no key.
    private static int slot(Node[] table, int feet, int blocks, int hits, Edits edits) {
        // Use the high bits to distribute both consecutive feet and power-of-two layer strides.
        int hash = feet + 31 * (blocks + 31 * (hits + 31 * edits.hash));
        int mask = table.length - 1;
        int i = (hash * HASH_MULTIPLIER) >>> Integer.numberOfLeadingZeros(mask);
        while (true) {
            Node n = table[i];
            if (n == null
                    || (n.feet == feet
                            && n.blocks == blocks
                            && n.hits == hits
                            && n.edits.equals(edits))) return i;
            i = (i + 1) & mask;
        }
    }

    /**
     * One resumable query over a snapshot that nobody changes meanwhile. The goal may lie outside
     * the snapshot; frontier then marks the columns where known terrain ends, and the cheapest way
     * to reach one of them, assuming open ground beyond, also ends the search.
     */
    final class Search {
        final byte[] cells;
        final int goal, gx, gy, gz;
        final MoveCosts costs;
        final int maxFall, breakCost;
        final boolean[] frontier;

        /** Frontier columns that earlier pieces of this journey have not already looked beyond. */
        IntPredicate unexplored = column -> false;

        /** Least estimate at the end of any earlier piece. */
        long nearest = Long.MAX_VALUE;

        /** Moves not to use, each as its start and end: start * size + end. */
        Set<Long> refused = Set.of();

        /** Finishing this many cells from the goal, counted along the axes, is good enough. */
        int reach;

        int lowEdge = EDGE, highEdge = size / layer - EDGE - 2;
        final PriorityQueue<Node> open = new PriorityQueue<>(ORDER);
        Node[] best = new Node[16];
        int count, expanded;
        Node s, root, closest;
        private Step wanted;
        private Node followed;
        // Repair: states of the old route that are still good, and the cost from each to its end.
        private Map<State, Integer> tail = Map.of();
        private List<Node> oldNodes = List.of();
        private Node junction;
        private long bound = Long.MAX_VALUE;

        Search(byte[] cells, int gx, int gy, int gz, Options options, boolean[] frontier) {
            costs = options.costs();
            maxFall = options.maxFall();
            breakCost = MoveCosts.TENTHS * options.breakTicks();
            this.cells = cells;
            this.gx = gx;
            this.gy = gy;
            this.gz = gz;
            this.frontier = frontier;
            boolean inside =
                    gx >= 0 && gx < width && gz >= 0 && gz < depth && gy >= 0 && gy < size / layer;
            goal = inside ? gx + width * gz + layer * gy : -1;
        }

        Node root(int start, int blocks, int hits) {
            return new Node(
                    start, blocks, hits, Edits.EMPTY, 0, estimate(start), null, null, start);
        }

        /** False if the root is not a place an actor can be. */
        boolean begin(Node from) {
            s = root = closest = from;
            if (!holds(from.feet)) return false;
            best[slot(best, from.feet, from.blocks, from.hits, from.edits)] = from;
            count = 1;
            open.add(from);
            return true;
        }

        /** Whether another advance could find more. */
        boolean exhausted() {
            return open.isEmpty();
        }

        /** The goal or a frontier, or null if this many more expansions did not settle it. */
        Node advance(int expansions) {
            while ((s = open.peek()) != null) {
                if (s.superseded) {
                    open.remove();
                    continue;
                }
                // Proving a repair optimal takes as long as planning afresh. Ten percent is near
                // enough.
                if (junction != null && s.estimate >= bound - bound / 11) return junction;
                if (arrives(s.feet) || frontier != null && s != root && atFrontier(s)) return s;
                Integer rest = tail.get(new State(s.feet, s.blocks, s.hits, s.edits));
                if (rest != null && s.cost + rest < bound) {
                    bound = s.cost + rest;
                    junction = s;
                }
                if (expansions-- == 0) break;
                open.remove();
                expanded++;
                if (s.estimate - s.cost < closest.estimate - closest.cost) closest = s;
                expand();
            }
            return junction;
        }

        boolean arrives(int f) {
            if (reach == 0) return f == goal;
            return Math.abs(f % width - gx)
                            + Math.abs(f % layer / width - gz)
                            + Math.abs(f / layer - gy)
                    <= reach;
        }

        private boolean atFrontier(Node n) {
            int y = n.feet / layer;
            if (!frontier[n.feet % layer] && y > lowEdge && y < highEdge) return false;
            if (n.estimate - n.cost
                    <= Math.min(nearest, root.estimate - root.cost) - costs.axisRate) return true;
            // Getting no closer is worth it only to get around something, and only into new
            // terrain.
            return unexplored.test(n.feet % layer);
        }

        /** The successor of a node by this exact step, or null if it is no longer possible. */
        Node follow(Node from, Step step) {
            s = from;
            wanted = step;
            followed = null;
            expand();
            wanted = null;
            return followed;
        }

        /**
         * Search for a way from the last good node of a broken route back to a later part of it.
         * nodes are the states of that later part, in order, sharing one cost origin.
         */
        void rejoin(List<Node> nodes) {
            tail = new HashMap<>();
            oldNodes = nodes;
            long end = nodes.getLast().estimate;
            for (Node n : nodes)
                tail.put(
                        new State(n.feet, n.blocks, n.hits, n.edits),
                        Math.toIntExact(end - n.cost));
        }

        /**
         * Steps to append after the node returned by advance: the rest of the old route, if it
         * rejoined.
         */
        List<Step> remainder(Node end) {
            if (end != junction) return List.of();
            int i = 0;
            while (!same(oldNodes.get(i), end)) i++;
            return oldNodes.subList(i + 1, oldNodes.size()).stream()
                    .map(n -> new Step(n.action, n.cell))
                    .toList();
        }

        private static boolean same(Node a, Node b) {
            return a.feet == b.feet
                    && a.blocks == b.blocks
                    && a.hits == b.hits
                    && a.edits.equals(b.edits);
        }

        private record State(int feet, int blocks, int hits, Edits edits) {}

        private long estimate(int f) {
            int dx = Math.abs(f % width - gx), dz = Math.abs(f % layer / width - gz);
            int rise = gy - f / layer;
            // Octile travel plus the least any edge charges per block of height beyond it.
            long whole =
                    (long) costs.axisRate * Math.max(dx, dz)
                            + (long) (costs.diagonalRate - costs.axisRate) * Math.min(dx, dz)
                            + Math.max((long) costs.riseRate * rise, -(long) costs.fallRate * rise);
            return Math.max(
                    0,
                    whole
                            - (long) reach
                                    * Math.max(
                                            costs.axisRate,
                                            Math.max(costs.riseRate, costs.fallRate)));
        }

        void offer(int f, int blocks, int hits, Edits edits, Action action, int cell, long cost) {
            if (wanted != null) {
                if (action == wanted.action
                        && cell == wanted.cell
                        && (followed == null || cost < followed.cost)) {
                    followed =
                            new Node(
                                    f,
                                    blocks,
                                    hits,
                                    edits,
                                    cost,
                                    cost + estimate(f),
                                    s,
                                    action,
                                    cell);
                }
                return;
            }
            int i = slot(best, f, blocks, hits, edits);
            Node prior = best[i];
            if (prior != null) {
                if (prior.cost <= cost) return;
                prior.superseded = true;
            } else {
                count++;
            }
            Node node = new Node(f, blocks, hits, edits, cost, cost + estimate(f), s, action, cell);
            best[i] = node;
            open.add(node);
            if (count >= best.length - best.length / 3) grow();
        }

        void grow() {
            Node[] larger = new Node[Math.multiplyExact(best.length, 2)];
            for (Node n : best) {
                if (n != null) larger[slot(larger, n.feet, n.blocks, n.hits, n.edits)] = n;
            }
            best = larger;
        }

        int at(int p) {
            int code = cells[p] & 0xFF;
            return s.edits == Edits.EMPTY || Arrays.binarySearch(s.edits.changed, p) < 0
                    ? code
                    : BlockCodes.toggle(code);
        }

        void move(int target, Action action, int cost) {
            if (!refused.isEmpty() && refused.contains((long) s.feet * size + target)) return;
            offer(target, s.blocks, s.hits, s.edits, action, target, s.cost + cost);
        }

        void mine(int p) {
            if (at(p) == CUBE && !retains(p))
                offer(
                        s.feet,
                        s.blocks,
                        s.hits - 1,
                        s.edits.toggle(p),
                        Action.MINE,
                        p,
                        s.cost + breakCost);
        }

        // Breaking this cube would break an attached ladder, door or carpet, or set water flowing.
        boolean retains(int p) {
            int x = p % width, z = p % layer / width;
            int above = p < size - layer ? at(p + layer) : AIR;
            return BlockCodes.water(above)
                    || BlockCodes.lava(above)
                    || above == BlockCodes.CARPET
                    || above >= BlockCodes.DOOR && above < BlockCodes.GATE
                    || x > 0 && clings(at(p - 1))
                    || x + 1 < width && clings(at(p + 1))
                    || z > 0 && clings(at(p - width))
                    || z + 1 < depth && clings(at(p + width));
        }

        boolean clings(int code) {
            return BlockCodes.water(code) || BlockCodes.lava(code) || ladder(code);
        }

        void place(int p) {
            offer(
                    s.feet,
                    s.blocks - 1,
                    s.hits,
                    s.edits.toggle(p),
                    Action.PLACE,
                    p,
                    s.cost + MoveCosts.PLACE);
        }

        boolean anchored(int p) {
            int x = p % width, z = p % layer / width;
            return solid(at(p - layer))
                    || solid(at(p + layer))
                    || x > 0 && solid(at(p - 1))
                    || x + 1 < width && solid(at(p + 1))
                    || z > 0 && solid(at(p - width))
                    || z + 1 < depth && solid(at(p + width));
        }

        // Heights below are sixteenths of a block above the base of the cell p they refer to.
        int stand(int p) {
            return BlockCodes.stand(at(p), at(p - layer));
        }

        boolean flat(int p, int height) {
            return BlockCodes.flat(at(height > 0 ? p : p - layer));
        }

        boolean grips(int p) {
            return BlockCodes.grip(at(p), p < layer ? UNKNOWN : at(p - layer)) >= 0;
        }

        /** Whether region of this column is empty between two heights. */
        boolean free(int p, int region, int low, int high) {
            for (int base = low & ~15; base < high; base += 16) {
                int cell = p + (base >> 4) * layer;
                if (cell >= size) return false;
                int code = at(cell);
                // Snow or flowing water in the feet cell is no obstacle, but nobody puts his head
                // in it.
                int layers =
                        base == (low & ~15) && BlockCodes.wade(code)
                                ? 0
                                : BlockCodes.layers(region, code);
                if (cell >= layer && BlockCodes.tall(at(cell - layer))) layers |= 0xFF;
                int from = Math.max(low - base, 0), to = Math.min(high - base, 16);
                if ((layers >> from & (1 << to - from) - 1) != 0) return false;
            }
            return true;
        }

        /** Highest surface in the half of this column touching a side, no higher than a limit. */
        int lip(int p, int side, int limit) {
            for (int base = limit - 1 & ~15; base >= 0; base -= 16) {
                int layers = BlockCodes.layers(BlockCodes.LIP + side, at(p + (base >> 4) * layer));
                layers &= (1 << Math.min(16, limit - base)) - 1;
                if (layers != 0) return base + 32 - Integer.numberOfLeadingZeros(layers);
            }
            return 0;
        }

        boolean holds(int f) {
            int code = at(f);
            if (code == WATER || code == BlockCodes.LAVA) {
                return body(at(f + layer))
                        && (code != WATER || flows(f))
                        && free(f + layer, BlockCodes.CENTER, 0, BODY - 16);
            }
            if (!charted(f)) return false;
            int height = grips(f) ? 0 : stand(f);
            return height >= 0 && free(f, BlockCodes.CENTER, height, height + BODY);
        }

        boolean body(int head) {
            return !BlockCodes.water(head) && !BlockCodes.wade(head) && !BlockCodes.lava(head);
        }

        final double[] flow = new double[2];

        /** Whether the current in this water cell is known; flow then holds its direction. */
        boolean flows(int p) {
            int x = p % width, z = p % layer / width;
            int[] beside = {
                near(z > 0, p - width),
                near(x + 1 < width, p + 1),
                near(z + 1 < depth, p + width),
                near(x > 0, p - 1)
            };
            int[] below = {
                near(z > 0, p - width - layer),
                near(x + 1 < width, p + 1 - layer),
                near(z + 1 < depth, p + width - layer),
                near(x > 0, p - 1 - layer)
            };
            return BlockCodes.flow(at(p), beside, below, flow);
        }

        /** No water here, or water whose current is known. */
        boolean charted(int p) {
            return !BlockCodes.water(at(p)) || flows(p);
        }

        private int near(boolean inside, int p) {
            return inside && p >= 0 ? at(p) : UNKNOWN;
        }

        /**
         * Cost of a cardinal step from here to p where either is in water, or -1 if its current is
         * unknown.
         */
        int stroke(int p, int out) {
            double along = 0;
            for (int cell : new int[] {s.feet, p}) {
                if (!BlockCodes.water(at(cell))) continue;
                if (!flows(cell)) return -1;
                along +=
                        (out == 1 ? flow[0] : out == 3 ? -flow[0] : out == 2 ? flow[1] : -flow[1])
                                / 2;
            }
            return MoveCosts.stroke(along);
        }

        int floor(int p, int height) {
            return at(height > 0 ? p : p - layer);
        }

        // A level step at a base cost, adjusted for what is underfoot at both ends.
        void step(int target, int base, int out, int height, int floor) {
            if (BlockCodes.water(at(target)) || BlockCodes.water(at(s.feet))) {
                int cost = stroke(target, out);
                if (cost >= 0) move(target, Action.WALK, Math.max(base, cost));
                return;
            }
            move(
                    target,
                    Action.WALK,
                    MoveCosts.paced(
                            base,
                            floor(s.feet, height),
                            at(s.feet),
                            floor(target, floor),
                            at(target)));
        }

        // Offer this door, gate or trapdoor. Callers skip the actor's own cell, where it would
        // swing
        // through the body, and the floor below.
        void use(int p) {
            int code = at(p);
            if (!BlockCodes.usable(code)) return;
            boolean opened = BlockCodes.open(code);
            if (opened && code >= BlockCodes.GATE && code < BlockCodes.FENCE) return;
            Edits edits = s.edits.toggle(p);
            if (door(code)) {
                // Doors come in pairs, counted from the bottom of the stack.
                int below = p;
                while (below >= layer && door(at(below - layer))) below -= layer;
                if (((p - below) / layer & 1) != 0 || p + layer >= size || !door(at(p + layer)))
                    return;
                edits = edits.toggle(p + layer);
            }
            offer(
                    s.feet,
                    s.blocks,
                    s.hits,
                    edits,
                    opened ? Action.CLOSE : Action.OPEN,
                    p,
                    s.cost + MoveCosts.USE);
        }

        // Cardinal moves from a floor or ladder to the next column. Edits need a plain cube stance.
        void side(int p, int out, int height, boolean hanging, boolean open) {
            int in = out ^ 2, below = at(p - layer);
            if (open) {
                int feet = at(p), head = at(p + layer);
                if (s.hits > 0) {
                    mine(p);
                    mine(p + layer);
                    if (feet == AIR) mine(p - layer);
                    if (head == AIR && p < size - 2 * layer) mine(p + 2 * layer);
                }
                if (s.blocks > 0 && feet == AIR) {
                    if (below == AIR) place(p - layer); // always anchored by our own floor
                    if (anchored(p)) place(p);
                }
            }
            if (!hanging && !BlockCodes.wade(at(s.feet))) {
                use(p);
                use(p + layer);
                use(p - layer);
            }
            int above = p < size - 2 * layer && !grips(p + layer) ? stand(p + layer) : -1;
            if (at(p) == WATER && BlockCodes.water(at(s.feet))) {
                // Out of a shallow stream into the deep water that feeds it.
                int f = s.feet;
                int cost =
                        body(at(p + layer))
                                        && free(f + layer, BlockCodes.SPAN + out, 0, BODY - 16)
                                        && free(p + layer, BlockCodes.SPAN + in, 0, BODY - 16)
                                ? stroke(p, out)
                                : -1;
                if (cost >= 0) move(p, Action.SWIM, cost);
            } else if (above >= 0) {
                if (!charted(p + layer)) return;
                arrive(p, p + layer, 16 + above, out, in, height, hanging);
            } else if (grips(p)) {
                // Stepping onto a dangling bottom rung would slip through it.
                if (height <= STEP
                        && (BlockCodes.firm(below) || grips(p - layer))
                        && passes(p, out, in, height)) {
                    move(p, Action.WALK, costs.walk);
                }
            } else if (stand(p) >= 0) {
                if (!charted(p)) return;
                arrive(p, p, stand(p), out, in, height, hanging);
            } else if (!BlockCodes.wade(at(p))
                    && passes(p, out, in, height)
                    && free(p, BlockCodes.SPAN + in, 0, height)) {
                fall(p, out, in, height, hanging);
            }
        }

        // A standing body fits through both halves of this boundary at the given feet height.
        boolean passes(int p, int out, int in, int height) {
            return free(s.feet, BlockCodes.SPAN + out, height, height + BODY)
                    && free(p, BlockCodes.SPAN + in, height, height + BODY);
        }

        // Reach a floor in column p whose height is measured from our own cell's base.
        void arrive(int p, int target, int floor, int out, int in, int height, boolean hanging) {
            int top = Math.max(height, floor);
            if (hanging) {
                if (floor <= STEP && passes(p, out, in, floor))
                    step(target, costs.walk, out, 0, floor & 15);
                else if (floor >= 16 && floor <= 19 && passes(p, out, in, floor)) {
                    move(target, Action.JUMP, MoveCosts.CLIMB_EXIT);
                }
                return;
            }
            if (floor < height - STEP) {
                if (!passes(p, out, in, height)) return;
                if (descends(out, height, floor))
                    step(target, costs.stairsDown, out, height, floor & 15);
                else move(target, Action.DROP, costs.drop(1));
                return;
            }
            // Entity.collide steps up at most 0.6 at a time, possibly twice: stairs, then their
            // top.
            int ledge = Math.max(height, lip(p, in, height + STEP));
            if (floor <= ledge + STEP
                    && passes(p, out, in, top)
                    && free(s.feet, BlockCodes.SPAN + out, height, height + BODY)
                    && free(p, BlockCodes.LIP + in, height + STEP, top + BODY)) {
                step(
                        target,
                        height - floor > 4 ? costs.stepDown : costs.walk,
                        out,
                        height,
                        floor & 15);
            } else if (floor > height
                    && floor - height <= RISE
                    && !grips(s.feet + layer)
                    && jumps(s.feet, height)
                    && (!BlockCodes.water(at(s.feet)) || sheltered(target))
                    && free(s.feet, BlockCodes.SPAN + out, height, floor + BODY + 1)
                    && free(p, BlockCodes.SPAN + in, floor, floor + BODY + 1)) {
                move(
                        target,
                        Action.JUMP,
                        BlockCodes.water(at(s.feet)) ? MoveCosts.WATER_EXIT : costs.jump);
            }
        }

        // Honey halves a jump and snow swallows it. Water lifts the actor instead.
        boolean jumps(int f, int height) {
            return floor(f, height) != BlockCodes.HONEY && at(f) != BlockCodes.POWDER_SNOW;
        }

        // Whether our own floor has a lower half toward this side, as stairs do.
        boolean descends(int out, int height, int floor) {
            int ledge = height > 0 ? lip(s.feet, out, height) : lip(s.feet - layer, out, 16) - 16;
            return ledge >= height - STEP && floor >= ledge - STEP;
        }

        // The body already fits beside us in column p, which has no floor there. Land on the first
        // thing below.
        void fall(int p, int out, int in, int height, boolean hanging) {
            int depth = 1;
            for (int q = p - layer;
                    q >= layer && depth <= MoveCosts.MAX_PLUNGE;
                    q -= layer, depth++) {
                if (at(q) == WATER) {
                    if (flows(q)) move(q, Action.DROP, costs.plunge(depth));
                    return;
                }
                if (grips(q)) {
                    if (depth <= maxFall) move(q, Action.DROP, costs.drop(depth));
                    return;
                }
                int floor = stand(q);
                if (floor >= 0) {
                    int distance = height + 16 * depth - floor;
                    if (!free(q, BlockCodes.SPAN + in, floor, 16)
                            || at(q) == BlockCodes.POWDER_SNOW && distance > SOFT_FALL
                            || !charted(q)) return;
                    if (!hanging && distance <= STEP)
                        step(q, distance > 4 ? costs.stepDown : costs.walk, out, height, floor);
                    else if (!hanging && descends(out, height, height - distance))
                        step(q, costs.stairsDown, out, height, floor);
                    else if (distance <= 16 * maxFall)
                        move(q, Action.DROP, costs.drop((distance + 15) / 16));
                    return;
                }
                if (BlockCodes.wade(at(q)) || !free(q, BlockCodes.SPAN + in, 0, 16)) return;
            }
        }

        // The 1.8-high standing body reaches just over three blocks at the apex.
        boolean arch(int p, int height) {
            return free(p, BlockCodes.WHOLE, height, height + 49);
        }

        // room is the number of cells between the actor and the snapshot edge.
        void gap(int stride, int room, int height) {
            int p = s.feet + stride;
            for (int empty = 0;
                    empty < room && empty <= costs.maxGap() && arch(p, height);
                    empty++, p += stride) {
                if (stand(p) == height) {
                    if (empty > 0
                            && flat(p, height)
                            && at(p) != BlockCodes.POWDER_SNOW
                            && !BlockCodes.water(at(p))
                            && BlockCodes.normal(floor(p, height)))
                        move(p, Action.GAP, costs.gap(empty));
                    return;
                }
                if (at(p) != AIR || at(p - layer) != AIR || deadly(p - layer)) return;
            }
        }

        // A current may carry the actor sideways on its way out of the water, so keep away from
        // fire.
        boolean sheltered(int landing) {
            return !besideFire(landing) && !besideFire(s.feet + layer);
        }

        boolean besideFire(int p) {
            int x = p % width, z = p % layer / width;
            return x > 0 && hot(at(p - 1))
                    || x + 1 < width && hot(at(p + 1))
                    || z > 0 && hot(at(p - width))
                    || z + 1 < depth && hot(at(p + width));
        }

        boolean hot(int code) {
            return BlockCodes.lava(code) || code == BlockCodes.FIRE;
        }

        // Slipping into this column would end in lava or fire or on magma.
        boolean deadly(int p) {
            while (p >= layer && at(p) == AIR) p -= layer;
            return hot(at(p)) || at(p) == BlockCodes.MAGMA;
        }

        // Cutting this corner is as safe as walking around it.
        boolean corner(int p, int height) {
            return free(p, BlockCodes.WHOLE, height, height + BODY) && !deadly(p - layer);
        }

        void diagonal(int p, int height) {
            if (stand(p) == height
                    && !grips(p)
                    && flat(p, height)
                    && !BlockCodes.wade(at(p))
                    && free(p, BlockCodes.WHOLE, height, height + BODY)) {
                move(
                        p,
                        Action.WALK,
                        MoveCosts.paced(
                                costs.diagonal, floor(s.feet, height), AIR, floor(p, height), AIR));
            }
        }

        // Out of lava, over more of it if need be. Nothing else leads into lava.
        void escape(int p, int out) {
            int in = out ^ 2, f = s.feet;
            if (at(p) == BlockCodes.LAVA) {
                if (body(at(p + layer))
                        && free(f + layer, BlockCodes.SPAN + out, 0, BODY - 16)
                        && free(p + layer, BlockCodes.SPAN + in, 0, BODY - 16)) {
                    move(p, Action.SWIM, MoveCosts.LAVA_STROKE);
                }
            } else {
                bank(p, out, in, MoveCosts.LAVA_STROKE);
            }
        }

        void bank(int p, int out, int in, int cost) {
            int f = s.feet;
            if (p >= size - 2 * layer) return;
            int bank = stand(p + layer);
            if (bank >= 0
                    && bank <= 3
                    && (at(f) != WATER || sheltered(p + layer))
                    && !grips(p + layer)
                    && !BlockCodes.wade(at(p + layer))
                    && free(f + layer, BlockCodes.SPAN + out, 0, bank + BODY + 1)
                    && free(p + layer, BlockCodes.SPAN + in, bank, bank + BODY + 1)) {
                move(p + layer, Action.JUMP, cost);
            }
        }

        // Cardinal moves from the water surface. Return whether a diagonal can cut this corner.
        boolean shore(int p, int out) {
            int in = out ^ 2, f = s.feet;
            int feet = at(p), head = at(p + layer);
            boolean passes =
                    body(head)
                            && free(f + layer, BlockCodes.SPAN + out, 0, BODY - 16)
                            && free(p + layer, BlockCodes.SPAN + in, 0, BODY - 16);
            if (feet == WATER) {
                int cost = passes ? stroke(p, out) : -1;
                if (cost < 0) return false;
                move(p, Action.SWIM, cost);
                return head == AIR;
            }
            if (grips(p)) {
                if (passes && free(p, BlockCodes.SPAN + in, 0, 16))
                    move(p, Action.WALK, MoveCosts.SWIM);
            } else if (BlockCodes.water(feet) && stand(p) == 0) {
                int cost = passes ? stroke(p, out) : -1;
                if (cost >= 0) move(p, Action.WALK, cost);
            } else {
                bank(p, out, in, MoveCosts.WATER_EXIT);
            }
            return false;
        }

        void swimDiagonal(int p) {
            // Rare enough across a current not to be worth a formula.
            if (at(p) != WATER
                    || at(p + layer) != AIR
                    || !flows(p)
                    || flow[0] != 0
                    || flow[1] != 0
                    || !flows(s.feet)
                    || flow[0] != 0
                    || flow[1] != 0) return;
            move(p, Action.SWIM, MoveCosts.SWIM_DIAGONAL);
        }

        void climb(int f, boolean hanging) {
            int up = f + layer, down = f - layer;
            if (up < size - layer
                    && grips(up)
                    && (hanging || jumps(f, stand(f)))
                    && free(up, BlockCodes.CENTER, 0, BODY)) {
                move(up, Action.CLIMB, MoveCosts.CLIMB_UP);
            }
            if (!hanging || down < layer) return;
            int floor = stand(down);
            if (at(down) == WATER && flows(down)
                    || grips(down)
                    || floor >= 0 && charted(down) && free(down, BlockCodes.CENTER, floor, 16)) {
                move(down, Action.CLIMB, MoveCosts.CLIMB_DOWN);
            }
        }

        void expand() {
            int f = s.feet, x = f % width, z = f % layer / width;
            if (at(f) == WATER) {
                boolean north = z > 0 && shore(f - width, 0),
                        east = x + 1 < width && shore(f + 1, 1);
                boolean south = z + 1 < depth && shore(f + width, 2),
                        west = x > 0 && shore(f - 1, 3);
                if (west && north) swimDiagonal(f - width - 1);
                if (east && north) swimDiagonal(f - width + 1);
                if (west && south) swimDiagonal(f + width - 1);
                if (east && south) swimDiagonal(f + width + 1);
                return;
            }
            if (at(f) == BlockCodes.LAVA) {
                if (z > 0) escape(f - width, 0);
                if (x + 1 < width) escape(f + 1, 1);
                if (z + 1 < depth) escape(f + width, 2);
                if (x > 0) escape(f - 1, 3);
                return;
            }
            boolean hanging = grips(f);
            boolean open = at(f) == AIR && at(f + layer) == AIR && solid(at(f - layer));
            int height = hanging ? 0 : stand(f);
            if (z > 0) side(f - width, 0, height, hanging, open);
            if (x + 1 < width) side(f + 1, 1, height, hanging, open);
            if (z + 1 < depth) side(f + width, 2, height, hanging, open);
            if (x > 0) side(f - 1, 3, height, hanging, open);
            climb(f, hanging);
            if (hanging) return;
            if (BlockCodes.wade(at(f))) return;
            use(f + layer);
            if (f < size - 2 * layer) use(f + 2 * layer);
            if (!flat(f, height)) return;
            if (costs.maxGap() > 0 && BlockCodes.normal(floor(f, height)) && arch(f, height)) {
                gap(-1, x, height);
                gap(1, width - 1 - x, height);
                gap(-width, z, height);
                gap(width, depth - 1 - z, height);
            }
            if (free(f, BlockCodes.WHOLE, height, height + BODY)) {
                boolean north = z > 0 && corner(f - width, height);
                boolean east = x + 1 < width && corner(f + 1, height);
                boolean south = z + 1 < depth && corner(f + width, height);
                boolean west = x > 0 && corner(f - 1, height);
                if (west && north) diagonal(f - width - 1, height);
                if (east && north) diagonal(f - width + 1, height);
                if (west && south) diagonal(f + width - 1, height);
                if (east && south) diagonal(f + width + 1, height);
            }
            if (open && f < size - 2 * layer) {
                if (s.hits > 0) mine(f + 2 * layer);
                if (s.blocks > 0 && at(f + 2 * layer) == AIR) {
                    offer(
                            f + layer,
                            s.blocks - 1,
                            s.hits,
                            s.edits.toggle(f),
                            Action.PILLAR,
                            f,
                            s.cost + MoveCosts.PILLAR);
                }
            }
        }
    }
}
