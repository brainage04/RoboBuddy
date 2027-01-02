package io.github.brainage04.robobuddy;

import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import io.github.brainage04.robobuddy.robot.navigation.RobotNavigation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Ten companions at once over generated terrain, each on the same errands in either mode. */
@SuppressWarnings("UnstableApiUsage") // Fabric's client GameTest API is experimental
public final class JourneyTerrainBenchmark implements FabricClientGameTest {
    private static final int ROBOTS = 10, LEGS = 6, LIMIT = 700, STILL = 160, AREA = 5, SPREAD = 44;
    private static final double SPEED = 1.15;

    private record Errand(BlockPos from, BlockPos to) {}

    private final class Worker {
        private final int id;
        private final RobotEntity robot;
        private final RobotNavigation navigation;
        private int leg, ticks, still, arrived, gaveUp, stuck, late, died, time;
        private float damage, health;
        private double missed;
        private Vec3 anchor;

        Worker(final ServerLevel level, final int id, final boolean journey) {
            this.id = id;
            this.robot = ModEntities.ROBOT.create(level, EntitySpawnReason.COMMAND);
            this.robot.removeAllGoals(
                    goal -> !(goal instanceof FloatGoal) && !(goal instanceof OpenDoorGoal));
            this.navigation = (RobotNavigation) this.robot.getNavigation();
            this.navigation.useJourney(journey);
            this.start();
            level.addFreshEntity(this.robot);
        }

        private Errand errand() {
            return JourneyTerrainBenchmark.this.errands[this.id][this.leg];
        }

        private void start() {
            final BlockPos from = this.errand().from;
            this.navigation.stop();
            this.robot.teleportTo(from.getX() + 0.5, from.getY(), from.getZ() + 0.5);
            this.robot.setDeltaMovement(Vec3.ZERO);
            this.robot.fallDistance = 0;
            this.robot.setHealth(this.robot.getMaxHealth());
            this.health = this.robot.getHealth();
            this.anchor = this.robot.position();
            this.ticks = this.still = 0;
        }

        boolean tick() {
            if (this.leg >= LEGS) {
                return false;
            }
            this.ticks++;
            final Vec3 p = this.robot.position();
            if (p.distanceTo(this.anchor) < 0.5) {
                this.still++;
            } else {
                this.anchor = p;
                this.still = 0;
            }
            this.damage += Math.max(0, this.health - this.robot.getHealth());
            this.health = this.robot.getHealth();
            final BlockPos to = this.errand().to;
            final double left = p.distanceTo(Vec3.atBottomCenterOf(to));
            String end = null;
            if (BlockPos.containing(p).distManhattan(to) <= 2) {
                this.arrived++;
                this.time += this.ticks;
                end = "arrived";
            } else if (!this.robot.isAlive()) {
                this.died++;
                end = "died";
            } else if (this.still >= STILL) {
                // Standing still with nothing to do is giving up; with a route in hand it is a
                // hang.
                if (this.navigation.isDone()) {
                    this.gaveUp++;
                } else {
                    this.stuck++;
                }
                end = this.navigation.isDone() ? "gave up" : "stuck";
            } else if (this.ticks >= LIMIT) {
                this.late++;
                end = "late";
            }
            if (end != null) {
                if (!end.equals("arrived")) {
                    this.missed += left;
                    System.out.printf(
                            Locale.ROOT,
                            "MISS %s journey=%b robot=%d leg=%d %s at %.1f %.1f %.1f for %s from %s, %.1f left, %s%n",
                            JourneyTerrainBenchmark.this.site,
                            JourneyTerrainBenchmark.this.journey,
                            this.id,
                            this.leg,
                            end,
                            p.x,
                            p.y,
                            p.z,
                            to.toShortString(),
                            this.errand().from.toShortString(),
                            left,
                            this.navigation.trouble()
                                    + " | in "
                                    + blocks(this.robot.level(), BlockPos.containing(p))
                                    + " | goal "
                                    + blocks(this.robot.level(), to));
                }
                if (++this.leg >= LEGS || end.equals("died")) {
                    this.leg = LEGS;
                    this.robot.discard();
                    return false;
                }
                this.start();
            }
            if (this.ticks % 10 == 1) {
                this.navigation.moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1, SPEED);
            }
            return true;
        }
    }

    private final Errand[][] errands = new Errand[ROBOTS][LEGS];
    private final List<Worker> workers = new ArrayList<>();
    private final List<Long> navigation = new ArrayList<>(), ticks = new ArrayList<>();
    private String site = "";
    private boolean journey;
    private long tickStart;
    private volatile boolean running;
    private volatile int idle;

    static boolean isRequested() {
        return System.getenv("JOURNEY_TERRAIN") != null;
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (!isRequested()) {
            return;
        }
        ServerTickEvents.START_SERVER_TICK.register(server -> this.tickStart = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(
                server -> {
                    final long spent = System.nanoTime() - this.tickStart;
                    if (this.idle > 0) {
                        this.ticks.add(spent);
                        this.idle--;
                    }
                    if (!this.running) {
                        return;
                    }
                    this.ticks.add(spent);
                    long all = 0;
                    boolean busy = false;
                    for (final Worker worker : this.workers) {
                        all += worker.navigation.takeNanos();
                        busy |= worker.tick();
                    }
                    this.navigation.add(all);
                    if (!busy) {
                        this.running = false;
                    }
                });
        try (var server =
                        context.worldBuilder()
                                .setUseConsistentSettings(false)
                                .adjustSettings(
                                        creator -> {
                                            creator.setSeed("20270102");
                                            creator.setDifficulty(Difficulty.PEACEFUL);
                                        })
                                .createServer(ClientGameTestServers.flatServerProperties());
                var _ = server.connect()) {
            context.waitTicks(40);
            this.measure(context, server);
        }
    }

    private static boolean isAsked(final String name) {
        final String asked = System.getenv("JOURNEY_TERRAIN");
        return asked.equals("all") || List.of(asked.split(",")).contains(name);
    }

    private void measure(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        this.site(context, server, "warm-up", BiomeTags.IS_FOREST, 0);
        this.site(context, server, "village", null, 0);
        this.site(context, server, "forest", BiomeTags.IS_FOREST, 2_000);
        this.site(context, server, "river", BiomeTags.IS_RIVER, 0);
        this.site(context, server, "hills", BiomeTags.IS_HILL, 0);
        this.site(context, server, "mountain", BiomeTags.IS_MOUNTAIN, 0);
    }

    private void site(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String name,
            final TagKey<Biome> biome,
            final int from) {
        if (!isAsked(name)) {
            return;
        }
        final BlockPos center =
                server.computeOnServer(
                        minecraft -> {
                            final ServerLevel level = minecraft.overworld();
                            final BlockPos origin = new BlockPos(from, 64, from);
                            if (biome == null) {
                                return level.findNearestMapStructure(
                                        StructureTags.VILLAGE, origin, 100, false);
                            }
                            final var found =
                                    level.findClosestBiome3d(
                                            holder -> holder.is(biome), origin, 6_400, 32, 64);
                            return found == null ? null : found.getFirst();
                        });
        if (center == null) {
            System.out.println("TERRAIN no " + name + " within reach");
            return;
        }
        server.runOnServer(
                minecraft -> {
                    for (int x = -AREA; x <= AREA; x++) {
                        for (int z = -AREA; z <= AREA; z++) {
                            minecraft
                                    .overworld()
                                    .setChunkForced(
                                            (center.getX() >> 4) + x,
                                            (center.getZ() >> 4) + z,
                                            true);
                            minecraft
                                    .overworld()
                                    .getChunk((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
                        }
                    }
                    final int top =
                            minecraft
                                    .overworld()
                                    .getHeight(
                                            Heightmap.Types.MOTION_BLOCKING,
                                            center.getX(),
                                            center.getZ());
                    final ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SPECTATOR);
                    player.teleportTo(
                            minecraft.overworld(),
                            center.getX(),
                            top + 32,
                            center.getZ() - 34,
                            Set.of(),
                            0,
                            45,
                            true);
                    this.site = name;
                    this.draw(minecraft.overworld(), center);
                });
        context.waitTicks(200);
        server.runOnServer(
                minecraft -> {
                    this.ticks.clear();
                    this.idle = 200;
                });
        while (this.idle > 0) {
            context.waitTicks(10);
        }
        server.runOnServer(
                minecraft ->
                        System.out.printf(
                                Locale.ROOT,
                                "TERRAIN {\"site\":\"%s\",\"mode\":\"no robots\",%s}%n",
                                name,
                                spread("tick", this.ticks)));
        for (final boolean mode : new boolean[] {false, true}) {
            server.runOnServer(
                    minecraft -> {
                        this.journey = mode;
                        this.workers.clear();
                        this.navigation.clear();
                        this.ticks.clear();
                        for (int i = 0; i < ROBOTS; i++) {
                            this.workers.add(new Worker(minecraft.overworld(), i, mode));
                        }
                        this.running = true;
                    });
            for (int shot = 0; this.running; shot++) {
                context.waitTicks(40);
                if (shot == 1) {
                    context.takeScreenshot("terrain-" + name + (mode ? "-journey" : "-current"));
                }
            }
            server.runOnServer(minecraft -> this.report(name, mode));
            context.waitTicks(20);
        }
        server.runOnServer(
                minecraft -> {
                    for (int x = -AREA; x <= AREA; x++) {
                        for (int z = -AREA; z <= AREA; z++) {
                            minecraft
                                    .overworld()
                                    .setChunkForced(
                                            (center.getX() >> 4) + x,
                                            (center.getZ() >> 4) + z,
                                            false);
                        }
                    }
                });
    }

    /**
     * Errands of 14 to 30 blocks between spots on the surface, in reach of the game's own path
     * finder.
     */
    private void draw(final ServerLevel level, final BlockPos center) {
        final Random random = new Random(center.asLong());
        for (int i = 0; i < ROBOTS; i++) {
            BlockPos at = this.spot(level, center, random);
            for (int k = 0; k < LEGS; k++) {
                BlockPos to;
                do {
                    to = this.spot(level, center, random);
                } while (to.distSqr(at) < 14 * 14 || to.distSqr(at) > 30 * 30);
                this.errands[i][k] = new Errand(at, to);
                at = to;
            }
        }
    }

    private BlockPos spot(final ServerLevel level, final BlockPos center, final Random random) {
        while (true) {
            final int x = center.getX() + random.nextInt(2 * SPREAD) - SPREAD,
                    z = center.getZ() + random.nextInt(2 * SPREAD) - SPREAD;
            final BlockPos pos =
                    new BlockPos(
                            x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            final var below = level.getBlockState(pos.below());
            if (below.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                    && level.getFluidState(pos).isEmpty()
                    && !level.getBlockState(pos).is(Blocks.POWDER_SNOW)
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    && level.getBlockState(pos.above())
                            .getCollisionShape(level, pos.above())
                            .isEmpty()) {
                return pos;
            }
        }
    }

    private static String blocks(final Level level, final BlockPos pos) {
        final StringBuilder text = new StringBuilder();
        for (int y = -1; y <= 1; y++) {
            text.append(
                            level.getBlockState(pos.above(y))
                                    .toString()
                                    .replace("Block{minecraft:", "")
                                    .replace("}", ""))
                    .append(' ');
        }
        return text.toString();
    }

    private static String spread(final String name, final List<Long> nanos) {
        final long[] sorted = nanos.stream().mapToLong(Long::longValue).sorted().toArray();
        return String.format(
                Locale.ROOT,
                "\"%s_mean_ms\":%.3f,\"%s_p50_ms\":%.3f,\"%s_p99_ms\":%.3f,\"%s_max_ms\":%.3f",
                name,
                Arrays.stream(sorted).average().orElse(0) / 1e6,
                name,
                sorted[sorted.length / 2] / 1e6,
                name,
                sorted[sorted.length * 99 / 100] / 1e6,
                name,
                sorted[sorted.length - 1] / 1e6);
    }

    private void report(final String name, final boolean mode) {
        int arrived = 0, gaveUp = 0, stuck = 0, late = 0, died = 0, time = 0;
        double damage = 0;
        for (final Worker w : this.workers) {
            arrived += w.arrived;
            gaveUp += w.gaveUp;
            stuck += w.stuck;
            late += w.late;
            died += w.died;
            time += w.time;
            damage += w.damage;
        }
        System.out.printf(
                Locale.ROOT,
                "TERRAIN {\"site\":\"%s\",\"mode\":\"%s\",\"errands\":%d,\"arrived\":%d,\"gave_up\":%d,\"stuck\":%d,"
                        + "\"late\":%d,\"died\":%d,\"damage\":%.1f,\"mean_ticks\":%.1f,\"ticks\":%d,%s,%s}%n",
                name,
                mode ? "journey" : "current",
                ROBOTS * LEGS,
                arrived,
                gaveUp,
                stuck,
                late,
                died,
                damage,
                time / (double) Math.max(1, arrived),
                this.navigation.size(),
                spread("nav", this.navigation),
                spread("tick", this.ticks));
    }
}
