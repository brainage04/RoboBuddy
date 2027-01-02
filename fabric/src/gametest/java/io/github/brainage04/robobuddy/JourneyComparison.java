package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.EnumRobotMode;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.navigation.RobotNavigation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Races RoboBuddy's current navigation against Journey on identical lanes in a live client. */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class JourneyComparison implements FabricClientGameTest {
    private static final int FLOOR = -40,
            WIDE = 9,
            PITCH = 11,
            TRIALS = 5,
            LIMIT = 1_500,
            STILL = 300;
    private static final double SPEED = 1.15; // RobotEntity.FOLLOW_SPEED
    private static final int FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final BlockState STONE = Blocks.STONE.defaultBlockState(),
            AIR = Blocks.AIR.defaultBlockState();
    private static final String[] ARMS = {"current", "current+doors", "journey"};

    private interface ILayout {
        void build(Lane lane, Random random);
    }

    private record Course(
            String name, int length, int goalX, int goalY, int goalZ, ILayout layout) {}

    /** One walled strip of world, in coordinates that start at its floor. */
    private record Lane(ServerLevel level, int x0, int z0, int length) {
        BlockPos at(final int x, final int y, final int z) {
            return new BlockPos(this.x0 + x, FLOOR + y, this.z0 + z);
        }

        void set(final int x, final int y, final int z, final BlockState state) {
            this.level.setBlock(this.at(x, y, z), state, FLAGS);
        }

        void fill(
                final int x0,
                final int y0,
                final int z0,
                final int x1,
                final int y1,
                final int z1,
                final BlockState state) {
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        this.set(x, y, z, state);
                    }
                }
            }
        }

        void wall(final int x, final int height) {
            this.fill(x, 0, 0, x, height - 1, WIDE - 1, Blocks.BRICKS.defaultBlockState());
        }

        void door(final int x, final int y, final int z) {
            final BlockState door =
                    Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
            this.set(x, y, z, door);
            this.set(x, y + 1, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        void column(final int x, final int z, final int height) {
            for (int y = -5; y < 8; y++) {
                this.set(x, y, z, y < height ? STONE : AIR);
            }
        }
    }

    private static BlockState stairs(final Direction up) {
        return Blocks.OAK_STAIRS
                .defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, up);
    }

    private static BlockState slab(final boolean top) {
        return Blocks.OAK_SLAB
                .defaultBlockState()
                .setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    private static final List<Course> COURSES =
            List.of(
                    new Course("flat", 24, 23, 0, 4, (l, r) -> {}),
                    new Course(
                            "doors",
                            24,
                            23,
                            0,
                            4,
                            (l, r) -> {
                                l.wall(6, 3);
                                l.wall(12, 3);
                                l.wall(18, 3);
                                l.door(6, 0, 2);
                                l.door(12, 0, 6);
                                l.door(18, 0, 4);
                            }),
                    new Course(
                            "stairs-slabs",
                            24,
                            23,
                            0,
                            4,
                            (l, r) -> {
                                for (int i = 0; i < 4; i++) {
                                    l.fill(4 + i, 0, 0, 4 + i, i, 8, STONE);
                                    l.fill(4 + i, i, 0, 4 + i, i, 8, stairs(Direction.EAST));
                                }
                                l.fill(8, 0, 0, 11, 3, 8, STONE);
                                for (int i = 0; i < 8; i++) {
                                    // Down half a block at a time.
                                    final int half = 7 - i;
                                    l.fill(12 + i, 0, 0, 12 + i, 3, 8, AIR);
                                    if (half > 0) {
                                        l.fill(
                                                12 + i,
                                                (half - 1) / 2,
                                                0,
                                                12 + i,
                                                (half - 1) / 2,
                                                8,
                                                slab(half % 2 == 0));
                                    }
                                }
                            }),
                    new Course(
                            "house",
                            20,
                            6,
                            4,
                            1,
                            (l, r) -> {
                                l.wall(4, 7);
                                l.wall(17, 7);
                                l.wall(9, 3);
                                l.door(4, 0, 1);
                                l.door(9, 0, 6);
                                l.fill(5, 0, 2, 7, 0, 4, Blocks.MOSS_CARPET.defaultBlockState());
                                l.fill(5, 3, 0, 16, 3, 8, Blocks.OAK_PLANKS.defaultBlockState());
                                l.fill(10, 3, 7, 13, 3, 7, AIR);
                                for (int i = 0; i < 4; i++) {
                                    l.fill(11 + i, 0, 7, 11 + i, i, 7, STONE);
                                    l.set(11 + i, i, 7, stairs(Direction.EAST));
                                }
                                l.set(14, 3, 7, stairs(Direction.EAST));
                                l.fill(10, 0, 8, 14, 2, 8, STONE);
                            }),
                    new Course(
                            "fence-gates",
                            18,
                            17,
                            0,
                            4,
                            (l, r) -> {
                                for (final int x : new int[] {6, 12}) {
                                    l.fill(
                                            x,
                                            0,
                                            0,
                                            x,
                                            0,
                                            8,
                                            Blocks.OAK_FENCE
                                                    .defaultBlockState()
                                                    .setValue(BlockStateProperties.NORTH, true)
                                                    .setValue(BlockStateProperties.SOUTH, true));
                                    l.set(
                                            x,
                                            0,
                                            x == 6 ? 6 : 2,
                                            Blocks.OAK_FENCE_GATE
                                                    .defaultBlockState()
                                                    .setValue(
                                                            BlockStateProperties.HORIZONTAL_FACING,
                                                            Direction.EAST));
                                }
                            }),
                    new Course(
                            "workshop-chest",
                            18,
                            15,
                            0,
                            4,
                            (l, r) -> {
                                l.wall(6, 3);
                                l.door(6, 0, 4);
                                for (int i = 0; i < 16; i++) {
                                    l.set(
                                            8 + r.nextInt(6),
                                            0,
                                            r.nextInt(9),
                                            Blocks.CRAFTING_TABLE.defaultBlockState());
                                }
                                l.set(7, 0, 4, AIR);
                                l.fill(8, 0, 2, 14, 0, 2, AIR);
                                l.fill(8, 0, 2, 8, 0, 5, AIR);
                                l.fill(14, 0, 2, 14, 0, 5, AIR);
                                l.set(15, 0, 4, Blocks.CHEST.defaultBlockState());
                            }),
                    new Course(
                            "gaps",
                            24,
                            23,
                            0,
                            4,
                            (l, r) -> {
                                l.fill(5, -4, 0, 5, -1, 8, AIR);
                                l.fill(10, -4, 0, 11, -1, 8, AIR);
                                l.fill(16, -4, 0, 18, -1, 8, AIR);
                            }),
                    new Course(
                            "gap-or-bridge",
                            24,
                            23,
                            0,
                            4,
                            (l, r) -> l.fill(10, -4, 1, 12, -1, 8, AIR)),
                    new Course(
                            "lava-bridge",
                            20,
                            19,
                            0,
                            4,
                            (l, r) -> {
                                l.fill(5, -2, 0, 14, -1, 8, Blocks.LAVA.defaultBlockState());
                                l.fill(5, -2, 2, 9, -1, 2, STONE);
                                l.fill(9, -2, 2, 9, -1, 6, STONE);
                                l.fill(9, -2, 6, 14, -1, 6, STONE);
                            }),
                    new Course(
                            "hazard-field",
                            24,
                            23,
                            0,
                            4,
                            (l, r) -> {
                                for (int x = 4; x < 21; x++) {
                                    for (int z = 0; z < WIDE; z++) {
                                        final int kind = r.nextInt(12);
                                        if (kind == 0) {
                                            l.set(x, -1, z, Blocks.NETHERRACK.defaultBlockState());
                                            l.set(x, 0, z, Blocks.FIRE.defaultBlockState());
                                        }
                                        if (kind == 1) {
                                            l.set(x, -1, z, Blocks.MAGMA_BLOCK.defaultBlockState());
                                        }
                                        if (kind == 2) {
                                            l.set(x, -1, z, Blocks.LAVA.defaultBlockState());
                                        }
                                    }
                                }
                            }),
                    new Course(
                            "canal",
                            20,
                            19,
                            0,
                            4,
                            (l, r) ->
                                    l.fill(8, -2, 0, 11, -1, 8, Blocks.WATER.defaultBlockState())),
                    new Course(
                            "hills",
                            30,
                            29,
                            0,
                            4,
                            (l, r) -> {
                                final double a = r.nextDouble() * 6, b = r.nextDouble() * 6;
                                for (int x = 3; x < 27; x++) {
                                    for (int z = 0; z < WIDE; z++) {
                                        final double ramp =
                                                Math.min(1, Math.min(x - 2, 27 - x) / 4.0);
                                        l.column(
                                                x,
                                                z,
                                                (int)
                                                        Math.round(
                                                                ramp
                                                                        * (2
                                                                                + 2
                                                                                        * Math.sin(
                                                                                                x
                                                                                                                / 2.5
                                                                                                        + a)
                                                                                        * Math.cos(
                                                                                                z
                                                                                                                / 3.0
                                                                                                        + b)
                                                                                + r.nextInt(2))));
                                    }
                                }
                            }),
                    new Course(
                            "ladder-cliff",
                            18,
                            16,
                            4,
                            4,
                            (l, r) -> {
                                l.fill(9, 0, 0, 17, 3, 8, STONE);
                                l.fill(
                                        8,
                                        0,
                                        4,
                                        8,
                                        3,
                                        4,
                                        Blocks.LADDER
                                                .defaultBlockState()
                                                .setValue(
                                                        BlockStateProperties.HORIZONTAL_FACING,
                                                        Direction.WEST));
                            }),
                    new Course(
                            "soft-ground",
                            24,
                            23,
                            0,
                            4,
                            (l, r) -> {
                                final Block[] soft = {
                                    Blocks.SOUL_SAND,
                                    Blocks.HONEY_BLOCK,
                                    Blocks.ICE,
                                    Blocks.POWDER_SNOW
                                };
                                for (int i = 0; i < 4; i++) {
                                    l.fill(
                                            4 + 4 * i,
                                            -1,
                                            0,
                                            6 + 4 * i,
                                            -1,
                                            i == 3 ? 6 : 8,
                                            soft[i].defaultBlockState());
                                }
                            }),
                    new Course("unreachable", 24, 23, 0, 4, (l, r) -> l.wall(14, 5)),
                    new Course("blocked-midway", 24, 23, 0, 4, (l, r) -> {}));

    /** One robot on one lane. */
    private static final class Runner {
        private final Course course;
        private final Lane lane;
        private final int arm, trial;
        private final RobotEntity robot;
        private final RobotNavigation navigation;
        private final BlockPos goal;
        private Vec3 last, anchor;
        private String trouble = "", verdict;
        private final List<String> troubles = new ArrayList<>();
        private int ticks, still, longest, hazard, hazards, falls;
        private boolean burning, fallen;
        private float health, damage;
        private long nanos, worst;
        private double distance;

        Runner(final Course course, final Lane lane, final int arm, final int trial) {
            this.course = course;
            this.lane = lane;
            this.arm = arm;
            this.trial = trial;
            this.goal = lane.at(course.goalX, course.goalY, course.goalZ);
            this.robot = ModEntities.ROBOT.create(lane.level, EntitySpawnReason.COMMAND);
            this.robot.removeAllGoals(goal -> true);
            goals(this.robot)
                    .addGoal(0, new FloatGoal(this.robot)); // the one movement goal always at work
            if (arm == 1) {
                goals(this.robot).addGoal(1, new OpenDoorGoal(this.robot, true));
            }
            this.navigation = (RobotNavigation) this.robot.getNavigation();
            this.navigation.useJourney(arm == 2);
            final BlockPos start = lane.at(1, 0, 1 + trial * 3 % 8);
            this.robot.snapTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, -90, 0);
            this.robot.setCustomName(Component.literal(ARMS[arm]));
            this.robot.setCustomNameVisible(true);
            lane.level.addFreshEntity(this.robot);
            this.last = this.anchor = this.robot.position();
            this.health = this.robot.getHealth();
        }

        void tick(final int now) {
            if (this.verdict != null) {
                return;
            }
            final Vec3 p = this.robot.position();
            if (now > 0) {
                this.ticks++;
                final long spent = this.navigation.takeNanos();
                this.nanos += spent;
                this.worst = Math.max(this.worst, spent);
                this.distance += p.subtract(this.last).horizontalDistance();
                this.observe(p);
            }
            this.last = p;
            final BlockPos at = BlockPos.containing(p.x, p.y + 0.01, p.z);
            if (!this.robot.isAlive()) {
                this.verdict = "died";
            } else if (at.distManhattan(this.goal) <= 1 && this.robot.onGround()) {
                this.verdict = "arrived";
            } else if (this.still >= STILL) {
                this.verdict = this.fallen ? "trapped in a pit" : "stuck";
            } else if (now >= LIMIT) {
                this.verdict = "out of time";
            }
            if (this.verdict != null) {
                this.report();
                this.robot.discard();
                return;
            }
            if (now % 10 == 0) {
                { // as often as FollowOwnerGoal
                    this.navigation.moveTo(
                            this.goal.getX() + 0.5,
                            this.goal.getY(),
                            this.goal.getZ() + 0.5,
                            1,
                            SPEED);
                }
            }
        }

        private void observe(final Vec3 p) {
            if (p.distanceTo(this.anchor) < 0.5) {
                this.still++;
            } else {
                this.anchor = p;
                this.still = 0;
            }
            this.longest = Math.max(this.longest, this.still);
            final AABB box = this.robot.getBoundingBox().deflate(0.001);
            final boolean hot =
                    this.lane
                                    .level
                                    .getBlockStates(box)
                                    .anyMatch(s -> s.is(Blocks.LAVA) || s.is(Blocks.FIRE))
                            || this.robot.onGround()
                                    && this.lane
                                            .level
                                            .getBlockState(BlockPos.containing(p.x, p.y - 0.2, p.z))
                                            .is(Blocks.MAGMA_BLOCK);
            if (hot) {
                this.hazard++;
            }
            if (hot && !this.burning) {
                this.hazards++;
            }
            this.burning = hot;
            this.damage += Math.max(0, this.health - this.robot.getHealth());
            this.health = this.robot.getHealth();
            final boolean low = p.y < FLOOR - 2.5;
            if (low && !this.fallen) {
                this.falls++;
            }
            this.fallen = low;
            final String now = this.navigation.trouble();
            if (!now.isEmpty() && !now.equals(this.trouble)) {
                this.troubles.add(now);
            }
            this.trouble = now;
        }

        private void report() {
            System.out.printf(
                    Locale.ROOT,
                    "RESULT {\"course\":\"%s\",\"arm\":\"%s\",\"trial\":%d,\"verdict\":\"%s\",\"ticks\":%d,"
                            + "\"distance\":%.1f,\"longest_still\":%d,\"hazards\":%d,\"hazard_ticks\":%d,\"damage\":%.1f,\"falls\":%d,"
                            + "\"nav_mean_us\":%.1f,\"nav_max_us\":%.1f,\"end\":\"%.1f %.1f %.1f\",\"troubles\":\"%s\"}%n",
                    this.course.name,
                    ARMS[this.arm],
                    this.trial,
                    this.verdict,
                    this.ticks,
                    this.distance,
                    this.longest,
                    this.hazards,
                    this.hazard,
                    this.damage,
                    this.falls,
                    this.nanos / 1e3 / Math.max(1, this.ticks),
                    this.worst / 1e3,
                    this.last.x - this.lane.x0,
                    this.last.y - FLOOR,
                    this.last.z - this.lane.z0,
                    String.join(" | ", this.troubles));
        }
    }

    static GoalSelector goals(final Mob mob) {
        try {
            final var field = Mob.class.getDeclaredField("goalSelector");
            field.setAccessible(true);
            return (GoalSelector) field.get(mob);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private final List<Runner> runners = new ArrayList<>();
    private volatile int clock = -1;
    private volatile boolean running;

    /** Set JOURNEY_COURSES to "all" or to a list of courses; without it this test does nothing. */
    static boolean isRequested() {
        return System.getenv("JOURNEY_COURSES") != null;
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (!isRequested()) {
            return;
        }
        ServerTickEvents.END_SERVER_TICK.register(
                server -> {
                    if (!this.running) {
                        return;
                    }
                    final int now = ++this.clock;
                    for (final Runner runner : this.runners) {
                        runner.tick(now);
                        if (now == 45 && runner.course.name.equals("blocked-midway")) {
                            runner.lane.wall(14, 3);
                            runner.lane.fill(14, 0, 0, 14, 2, 0, AIR);
                        }
                    }
                    if (this.runners.stream().allMatch(runner -> runner.verdict != null)) {
                        this.running = false;
                    }
                });
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "Journey comparison",
                server -> {},
                server -> this.race(context, server));
    }

    private void race(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final String asked = System.getenv("JOURNEY_COURSES");
        final String only = asked.equals("all") ? null : asked;
        final List<String> names =
                only == null
                        ? COURSES.stream().map(Course::name).toList()
                        : List.of(only.split(","));
        for (final String name : names) {
            final Course course =
                    COURSES.stream().filter(c -> c.name.equals(name)).findAny().orElse(null);
            if (course == null) {
                continue;
            }
            final int i = COURSES.indexOf(course);
            final int x0 = 64 * i;
            server.runOnServer(minecraft -> this.build(minecraft, course, x0));
            context.waitTicks(60);
            server.runOnServer(
                    minecraft -> {
                        for (int lane = 0; lane < TRIALS * ARMS.length; lane++) {
                            this.runners.add(
                                    new Runner(
                                            course,
                                            new Lane(
                                                    minecraft.overworld(),
                                                    x0,
                                                    lane * PITCH,
                                                    course.length),
                                            lane % ARMS.length,
                                            lane / ARMS.length));
                        }
                        this.clock = -1;
                        this.running = true;
                    });
            for (int shot = 0; this.running; shot++) {
                context.waitTicks(30);
                if (shot < 4) {
                    context.takeScreenshot("journey-" + course.name + "-" + shot);
                }
            }
            server.runOnServer(minecraft -> this.runners.clear());
        }
        if (only == null || only.contains("follow")) {
            this.follow(context, server);
        }
    }

    /** The robot's own goals, following the client's player over one lane at walking speed. */
    private final class Walk {
        private static final double PACE = 0.2159; // blocks per tick
        private static final int REST = 100;
        private final ServerPlayer player;
        private final Lane lane;
        private final RobotEntity robot;
        private final int arm, trial;
        private final double[][] path = {
            {2, 0, 4.5},
            {5.5, 0, 2.5},
            {7.5, 0, 2.5},
            {10, 0, 4.5},
            {14, 4, 4.5},
            {17, 4, 4.5},
            {18, 0, 4.5},
            {21, 0, 4.5},
            {25, 0, 4.5},
            {28, 0, 2.5},
            {34, 0, 2.5},
            {38, 0, 4.5}
        };
        private int leg, ticks, teleports, rest, hazards;
        private double far, total;
        private long nanos;
        private Vec3 at, last;

        Walk(final ServerPlayer player, final Lane lane, final int arm, final int trial) {
            this.player = player;
            this.lane = lane;
            this.arm = arm;
            this.trial = trial;
            this.at = this.point(0);
            player.setGameMode(GameType.CREATIVE);
            player.connection.teleport(this.at.x, this.at.y, this.at.z, -90, 15);
            this.robot = ModEntities.ROBOT.create(lane.level, EntitySpawnReason.COMMAND);
            if (arm == 1) {
                goals(this.robot).addGoal(1, new OpenDoorGoal(this.robot, true));
            }
            ((RobotNavigation) this.robot.getNavigation()).useJourney(arm == 2);
            this.robot.snapTo(lane.x0 + 1.5, FLOOR, lane.z0 + 1.5 + trial, -90, 0);
            this.robot.tame(player);
            this.robot.setMode(EnumRobotMode.FOLLOW);
            lane.level.addFreshEntity(this.robot);
            this.last = this.robot.position();
        }

        private Vec3 point(final int i) {
            return new Vec3(
                    this.lane.x0 + this.path[i][0],
                    FLOOR + this.path[i][1],
                    this.lane.z0 + this.path[i][2]);
        }

        boolean tick() {
            this.ticks++;
            if (this.leg < this.path.length - 1) {
                final Vec3 to = this.point(this.leg + 1), way = to.subtract(this.at);
                this.at = way.length() <= PACE ? to : this.at.add(way.normalize().scale(PACE));
                if (this.at == to) {
                    this.leg++;
                }
            } else {
                this.rest++;
            }
            // The player opens the door in passing and shuts it behind him.
            final double x = this.at.x - this.lane.x0;
            final BlockPos door = this.lane.at(6, 0, 2);
            final BlockState state = this.lane.level.getBlockState(door);
            if (x > 5 && x < 5.3 || x > 7.6 && x < 7.9) {
                ((DoorBlock) state.getBlock()).setOpen(null, this.lane.level, state, door, x < 6);
            }
            this.player.connection.teleport(this.at.x, this.at.y, this.at.z, -90, 15);
            final Vec3 p = this.robot.position();
            final double gap = p.distanceTo(this.at);
            this.total += gap;
            this.far = Math.max(this.far, gap);
            if (p.distanceTo(this.last) > 2) {
                this.teleports++;
                System.out.printf(
                        Locale.ROOT,
                        "TELEPORT %s from %.1f %.1f %.1f, player at %.1f%n",
                        ARMS[this.arm],
                        this.last.x - this.lane.x0,
                        this.last.y - FLOOR,
                        this.last.z - this.lane.z0,
                        x);
            }
            this.last = p;
            this.nanos += ((RobotNavigation) this.robot.getNavigation()).takeNanos();
            if (this.lane
                    .level
                    .getBlockStates(this.robot.getBoundingBox().deflate(0.001))
                    .anyMatch(s -> s.is(Blocks.LAVA))) {
                this.hazards++;
            }
            if (this.rest < REST && this.robot.isAlive()) {
                return true;
            }
            System.out.printf(
                    Locale.ROOT,
                    "FOLLOW {\"arm\":\"%s\",\"trial\":%d,\"alive\":%b,\"teleports\":%d,\"mean_distance\":%.1f,"
                            + "\"max_distance\":%.1f,\"end_distance\":%.1f,\"health\":%.0f,\"lava_ticks\":%d,\"nav_mean_us\":%.1f,\"trouble\":\"%s\"}%n",
                    ARMS[this.arm],
                    this.trial,
                    this.robot.isAlive(),
                    this.teleports,
                    this.total / this.ticks,
                    this.far,
                    gap,
                    this.robot.getHealth(),
                    this.hazards,
                    this.nanos / 1e3 / this.ticks,
                    ((RobotNavigation) this.robot.getNavigation()).trouble());
            this.robot.discard();
            return false;
        }
    }

    private volatile Walk walk;

    private void follow(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        ServerTickEvents.END_SERVER_TICK.register(
                minecraft -> {
                    if (this.walk != null && !this.walk.tick()) {
                        this.walk = null;
                    }
                });
        final int x0 = 64 * COURSES.size();
        final Course course =
                new Course(
                        "follow",
                        40,
                        38,
                        0,
                        4,
                        (l, r) -> {
                            l.wall(6, 3);
                            l.door(6, 0, 2);
                            for (int i = 0; i < 4; i++) {
                                l.fill(10 + i, 0, 0, 10 + i, i, 8, STONE);
                                l.fill(10 + i, i, 0, 10 + i, i, 8, stairs(Direction.EAST));
                            }
                            l.fill(14, 0, 0, 17, 3, 8, STONE);
                            l.fill(18, 0, 7, 20, 2, 8, STONE); // a way down in steps of one and two
                            l.fill(18, 2, 7, 18, 2, 8, STONE);
                            l.fill(20, 1, 7, 20, 2, 8, AIR);
                            l.fill(22, -4, 0, 23, -1, 8, AIR); // a gap the player jumps
                            l.fill(28, -2, 0, 33, -1, 8, Blocks.LAVA.defaultBlockState());
                            l.fill(28, -2, 2, 33, -1, 2, STONE);
                        });
        server.runOnServer(minecraft -> this.build(minecraft, course, x0));
        context.waitTicks(60);
        for (int i = 0; i < 15; i++) {
            final int n = i;
            server.runOnServer(
                    minecraft ->
                            this.walk =
                                    new Walk(
                                            minecraft.getPlayerList().getPlayers().getFirst(),
                                            new Lane(
                                                    minecraft.overworld(),
                                                    x0,
                                                    n * PITCH,
                                                    course.length),
                                            n % 3,
                                            n / 3));
            while (this.walk != null) {
                context.waitTicks(10);
            }
        }
    }

    private void build(final MinecraftServer minecraft, final Course course, final int x0) {
        final ServerLevel level = minecraft.overworld();
        final int end = TRIALS * ARMS.length * PITCH;
        for (int x = x0 - 16; x <= x0 + course.length + 16; x += 16) {
            for (int z = -16; z <= end + 16; z += 16) {
                level.setChunkForced(x >> 4, z >> 4, true);
            }
        }
        for (int i = 0; i < TRIALS * ARMS.length; i++) {
            final Lane lane = new Lane(level, x0, i * PITCH, course.length);
            lane.fill(-1, -6, -1, course.length, 8, WIDE, Blocks.BARRIER.defaultBlockState());
            lane.fill(0, -5, 0, course.length - 1, -1, WIDE - 1, STONE);
            lane.fill(0, 0, 0, course.length - 1, 8, WIDE - 1, AIR);
            course.layout.build(lane, new Random(course.name.hashCode() * 31L + i / ARMS.length));
        }
        final ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(level, x0 + course.length / 2.0, FLOOR + 15, -3, Set.of(), 0, 52, true);
    }
}
