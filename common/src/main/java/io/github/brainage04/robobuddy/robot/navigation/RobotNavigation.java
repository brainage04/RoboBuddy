package io.github.brainage04.robobuddy.robot.navigation;

import io.github.brainage04.pathfinding.ActionPlanner;
import io.github.brainage04.pathfinding.Journey;
import io.github.brainage04.pathfinding.LevelSnapshots;
import io.github.brainage04.pathfinding.PlayerMotion;
import io.github.brainage04.pathfinding.VanillaBlocks;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The game's ground navigation, or a {@link Journey} that moves the robot by player rules. Goals
 * that compute a {@link Path} themselves, such as fighting and fleeing, always use the former.
 */
public final class RobotNavigation extends GroundPathNavigation {
    /** Search steps per tick for all robots of a level together, and the least and most for one. */
    private static final int SLICES = 400;

    private static final int MIN_SLICE = 25;
    private static final int MAX_SLICE = 150;
    private static final int LIMIT = 3_000;
    private static final int CHUNK_RADIUS = 2;
    private static final int CHUNKS_PER_TICK = 4;

    /** Only fluids change without a call to shouldRecomputePath. */
    private static final int POLL_INTERVAL = 5;

    private static final int BLOCKED_TICKS = 100;

    /** Chunks outside the radius are never read, so there is nothing to wait for. */
    private static final int PATIENCE = 0;

    private static final VanillaBlocks BLOCKS = new VanillaBlocks(state -> false);
    private static final Map<Level, WeakReference<Shared>> SHARED = new WeakHashMap<>();

    private boolean enabled = Boolean.getBoolean("robobuddy.journey");
    private @Nullable Shared shared;
    private final RobotDoors doors;

    /** Kept after it ends, since a new one costs over half a megabyte. */
    private @Nullable Journey journey;

    private boolean underway;
    private boolean moving;
    private PlayerMotion.@Nullable Input keys;
    private boolean halting;
    private boolean sprint;
    private int reach;
    private boolean edited;
    private BlockPos goal = BlockPos.ZERO;
    private long blockedUntil;
    private String trouble = "";
    private long nanos;

    public RobotNavigation(final Mob mob, final Level level) {
        super(mob, level);
        this.doors = new RobotDoors(mob, level);
    }

    public void useJourney(final boolean use) {
        this.stop();
        this.journey = null;
        this.underway = false;
        this.keys = null;
        this.enabled = use;
    }

    /** What to press this tick, or null while the game's own controls move the robot. */
    public PlayerMotion.@Nullable Input keys() {
        return this.keys;
    }

    /** Time spent on finding and following paths, in either mode, since the last call. */
    public long takeNanos() {
        final long spent = this.nanos;
        this.nanos = 0;
        return spent;
    }

    /** Why the last journey had to start over or gave up. */
    public String trouble() {
        return this.trouble;
    }

    boolean isUnderway() {
        return this.underway;
    }

    private boolean travel(final BlockPos target, final int range, final double speed) {
        final boolean failed =
                target.equals(this.goal) && this.level.getGameTime() < this.blockedUntil;
        if (failed) {
            return false;
        }
        this.path = null;
        this.goal = target.immutable();
        final boolean run = speed >= 1.0;
        if (this.journey != null && run == this.sprint && range == this.reach) {
            this.journey.retarget(target.getX(), target.getY(), target.getZ());
        } else {
            this.sprint = run;
            this.reach = range;
            this.journey =
                    new Journey(
                            this.snapshots().store(),
                            run ? ActionPlanner.Options.SPRINTING : ActionPlanner.Options.WALKING,
                            target.getX(),
                            target.getY(),
                            target.getZ(),
                            range,
                            MAX_SLICE,
                            LIMIT);
            this.journey.patience(PATIENCE);
            this.journey.settleForNearest();
            this.journey.body(this.mob.getBbHeight());
        }
        this.underway = true;
        this.halting = false;
        return true;
    }

    /** The game reports every block whose shape changes here. */
    @Override
    public boolean shouldRecomputePath(final @NotNull BlockPos pos) {
        if (this.shared != null) {
            this.shared.snapshots.changed(pos);
        }
        return !this.underway && super.shouldRecomputePath(pos);
    }

    private LevelSnapshots snapshots() {
        if (this.shared == null) {
            final WeakReference<Shared> known = SHARED.get(this.level);
            this.shared = known == null ? null : known.get();
            if (this.shared == null) {
                this.shared = new Shared(this.level);
                SHARED.put(this.level, new WeakReference<>(this.shared));
            }
        }
        this.shared.snapshots.listen();
        return this.shared.snapshots;
    }

    /** What all robots of one level have in common. */
    private static final class Shared {
        private final Level level;
        private final LevelSnapshots snapshots;
        private long tick = -1;
        private int searching;
        private int before;
        private int chunks;

        Shared(final Level level) {
            this.level = level;
            this.snapshots = new LevelSnapshots(level, BLOCKS, CHUNKS_PER_TICK, POLL_INTERVAL);
        }

        private void startTick(final long now) {
            if (now != this.tick) {
                this.before = this.searching;
                this.searching = 0;
                this.chunks = CHUNKS_PER_TICK;
                this.tick = now;
            }
        }

        /** Whether the surroundings of this robot have been read. */
        boolean read(final BlockPos pos) {
            this.startTick(this.level.getGameTime());
            this.chunks = this.snapshots.update(pos, CHUNK_RADIUS, this.chunks);
            return this.chunks > 0;
        }

        /** An equal share for each robot, going by how many searched during the last tick. */
        int slice(final boolean searches) {
            this.startTick(this.level.getGameTime());
            if (searches) {
                this.searching++;
            }
            return Math.clamp(
                    SLICES / Math.max(1, Math.max(this.before, this.searching)),
                    MIN_SLICE,
                    MAX_SLICE);
        }
    }

    @Override
    public boolean moveTo(final double x, final double y, final double z, final double speed) {
        return this.moveTo(x, y, z, 1, speed);
    }

    @Override
    public boolean moveTo(
            final double x, final double y, final double z, final int range, final double speed) {
        final long start = System.nanoTime();
        final boolean found =
                this.enabled
                        ? this.travel(BlockPos.containing(x, y, z), range, speed)
                        : super.moveTo(x, y, z, range, speed);
        this.nanos += System.nanoTime() - start;
        return found;
    }

    @Override
    public boolean moveTo(final @NotNull Entity target, final int range, final double speed) {
        final long start = System.nanoTime();
        final boolean found =
                this.enabled
                        ? this.travel(target.blockPosition(), range, speed)
                        : super.moveTo(target, range, speed);
        this.nanos += System.nanoTime() - start;
        return found;
    }

    @Override
    public boolean moveTo(final @Nullable Path path, final double speed) {
        this.halt();
        return super.moveTo(path, speed);
    }

    private void halt() {
        if (this.underway && !this.halting) {
            this.journey.halt();
            this.halting = true;
        }
    }

    @Override
    public void stop() {
        super.stop();
        this.halt();
    }

    @Override
    public boolean isDone() {
        return (!this.underway || this.halting) && super.isDone();
    }

    @Override
    public void tick() {
        final long start = System.nanoTime();
        if (this.shared != null) {
            this.shared.snapshots.listen();
        }
        this.doors.tick(this.underway);
        this.follow();
        this.nanos += System.nanoTime() - start;
    }

    private void follow() {
        this.keys = null;
        if (!this.underway) {
            super.tick();
            return;
        }
        this.snapshots();
        final boolean known = this.shared.read(this.mob.blockPosition());
        if (!known && !this.moving) {
            return;
        }
        this.journey.slice(this.shared.slice(this.journey.searching()));
        final Journey.Command command =
                this.journey.tick(
                        new Journey.Actor(
                                LevelSnapshots.state(this.mob, BLOCKS), 0, 0, false, this.edited));
        this.edited = false;
        this.moving = command.status() == Journey.Status.MOVING;
        this.trouble = this.journey.trouble();
        this.keys = command.keys();
        if (command.edit() != null) {
            this.use(command.edit());
        }
        switch (command.status()) {
            case ARRIVED -> this.underway = false;
            case BLOCKED -> {
                this.underway = false;
                this.blockedUntil = this.level.getGameTime() + BLOCKED_TICKS;
            }
            default -> {}
        }
    }

    private void use(final Journey.Edit edit) {
        final BlockPos pos = new BlockPos(edit.x(), edit.y(), edit.z());
        if (this.doors.use(pos, edit.action() == ActionPlanner.Action.OPEN)) {
            this.snapshots().changed(pos);
            this.snapshots().changed(pos.above());
            this.edited = true;
        }
    }

    /** Puts every door back at once, since the robot will not be there to do it later. */
    public void leave() {
        this.doors.restoreAll();
    }
}
