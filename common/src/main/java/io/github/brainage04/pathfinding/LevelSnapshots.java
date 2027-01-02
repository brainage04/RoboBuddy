package io.github.brainage04.pathfinding;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps a SectionStore in step with a client or server level, without mixins. Only reads chunks
 * that are already loaded; it never loads any. Call everything from the thread that ticks the
 * level.
 */
public final class LevelSnapshots {
    private static final int NEAR = 4; // the longest jump
    private static final int VOLUME = 16 * 16 * 16;
    private static final byte[] AIR = {(byte) BlockCodes.AIR};
    private final Level level;
    private final VanillaBlocks blocks;
    private final SectionStore store;
    private final Set<Long> held = new HashSet<>();
    private final int chunksPerTick, interval;
    private long round, updates, heard;

    /** chunksPerTick bounds the chunks read for the first time in one update. */
    public LevelSnapshots(Level level, VanillaBlocks blocks, int chunksPerTick) {
        this(level, blocks, chunksPerTick, 1);
    }

    /**
     * interval is the number of updates per look at the level for changes. Callers that pass block
     * changes to changed and call listen can afford a longer one, which then only has to catch what
     * they missed.
     */
    public LevelSnapshots(Level level, VanillaBlocks blocks, int chunksPerTick, int interval) {
        this.interval = interval;
        this.level = level;
        this.blocks = blocks;
        this.chunksPerTick = chunksPerTick;
        store = new SectionStore(level.getMinSectionY(), level.getSectionsCount());
    }

    public SectionStore store() {
        return store;
    }

    /**
     * Once per tick and actor. Takes in newly loaded chunks within a radius, nearest first, drops
     * unloaded ones, and re-reads the blocks around the actor plus one section in turn: every other
     * tick one of the eight nearest. Callers that see block updates should also pass them to
     * changed, or a change farther away can go unnoticed until the actor gets there. Returns
     * whether every loaded chunk within the radius has been read. Until then a journey that has not
     * set off yet does better to wait: it would head for the edge of what is known.
     */
    public boolean update(BlockPos actor, int radius) {
        return update(actor, radius, chunksPerTick) > 0;
    }

    /**
     * The same, reading at most budget new chunks, for callers that share a budget among actors.
     * Returns what is left of it. Nothing left means that there may be more to read.
     */
    public int update(BlockPos actor, int radius, int budget) {
        int cx = actor.getX() >> 4, cz = actor.getZ() >> 4;
        held.removeIf(
                key -> {
                    int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                    if (chunk(x, z) != null) return false;
                    store.unload(x, z);
                    return true;
                });
        for (int r = 0; r <= radius && budget > 0; r++) {
            for (int x = cx - r; x <= cx + r && budget > 0; x++) {
                int step = Math.abs(x - cx) == r || r == 0 ? 1 : 2 * r;
                for (int z = cz - r; z <= cz + r && budget > 0; z += step) {
                    if (store.loaded(x, z)) continue;
                    LevelChunk chunk = chunk(x, z);
                    if (chunk == null) continue;
                    load(chunk, x, z);
                    budget--;
                }
            }
        }
        if (++updates % interval != 0) return budget;
        // What the actor is about to touch is always current. The rest follows in turn.
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        actor.offset(-NEAR, -NEAR, -NEAR), actor.offset(NEAR, NEAR, NEAR))) {
            int code = blocks.code(level.getBlockState(pos)) & 0xFF;
            if (code != store.code(pos.getX(), pos.getY(), pos.getZ())
                    && store.loaded(pos.getX() >> 4, pos.getZ() >> 4)
                    && !level.isOutsideBuildHeight(pos.getY())) {
                store.set(pos.getX(), pos.getY(), pos.getZ(), (byte) code);
            }
        }
        int side = 2 * radius + 1;
        int turn = (int) (round++ / 2 & 0xFFFF);
        if ((round & 1) == 0) {
            reread(
                    (actor.getX() - 8 >> 4) + (turn & 1),
                    (actor.getY() - 8 >> 4) + (turn >> 1 & 1),
                    (actor.getZ() - 8 >> 4) + (turn >> 2 & 1));
        } else {
            int column = turn / level.getSectionsCount() % (side * side);
            reread(
                    cx - radius + column % side,
                    level.getMinSectionY() + turn % level.getSectionsCount(),
                    cz - radius + column / side);
        }
        return budget;
    }

    /**
     * Call every tick for as long as block changes are passed to changed. After a tick without a
     * call nobody knows what changed, so everything is read afresh.
     */
    public void listen() {
        long now = level.getGameTime();
        if (now - heard > 1) {
            for (long key : held) store.unload(ChunkPos.getX(key), ChunkPos.getZ(key));
            held.clear();
        }
        heard = now;
    }

    /** A block update or prediction at this position. */
    public void changed(BlockPos pos) {
        if (store.loaded(pos.getX() >> 4, pos.getZ() >> 4)) {
            store.set(pos.getX(), pos.getY(), pos.getZ(), blocks.code(level.getBlockState(pos)));
        }
    }

    /**
     * What Journey needs to know about the movement of a player, or of a mob that moves like one.
     */
    public static PlayerMotion.State state(LivingEntity player, VanillaBlocks blocks) {
        Vec3 v = player.getDeltaMovement();
        return new PlayerMotion.State(
                player.getX(),
                player.getY(),
                player.getZ(),
                v.x,
                v.y,
                v.z,
                player.onGround(),
                player.isSprinting(),
                player.horizontalCollision && !player.minorHorizontalCollision,
                player.isShiftKeyDown(),
                player.fallDistance,
                blocks.code(
                                player.level()
                                        .getBlockState(
                                                player.getBlockPosBelowThatAffectsMyMovement()))
                        & 0xFF);
    }

    private LevelChunk chunk(int x, int z) {
        return level.getChunkSource().getChunkNow(x, z);
    }

    private void load(LevelChunk chunk, int x, int z) {
        LevelChunkSection[] from = chunk.getSections();
        byte[][] sections = new byte[from.length][];
        for (int s = 0; s < from.length; s++) sections[s] = encode(from[s]);
        store.load(x, z, sections);
        held.add(ChunkPos.pack(x, z));
    }

    private void reread(int x, int section, int z) {
        int index = section - level.getMinSectionY();
        LevelChunk chunk =
                index < 0 || index >= level.getSectionsCount() || !store.loaded(x, z)
                        ? null
                        : chunk(x, z);
        if (chunk != null) store.update(x, section, z, encode(chunk.getSections()[index]));
    }

    private byte[] encode(LevelChunkSection section) {
        if (section.hasOnlyAir()) return AIR;
        byte[] codes = new byte[VOLUME];
        boolean uniform = true;
        for (int i = 0; i < VOLUME; i++) {
            codes[i] = blocks.code(section.getBlockState(i & 15, i >> 8, i >> 4 & 15));
            uniform &= codes[i] == codes[0];
        }
        return uniform ? new byte[] {codes[0]} : codes;
    }
}
