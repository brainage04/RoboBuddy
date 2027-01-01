package io.github.brainage04.robobuddy.robot.work;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.Nameable;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Finds the sorting containers around a point. Copper chests and barrels are inputs, and so is any
 * chest renamed {@value #INPUT_NAME}. Every other chest is a destination.
 */
public final class ContainerScanner {
    public static final String INPUT_NAME = "input";

    private ContainerScanner() {}

    public static @NotNull List<ContainerTarget> scan(
            final @NotNull ServerLevel level,
            final @NotNull BlockPos center,
            final int radius,
            final int vertical) {
        final AABB box = new AABB(center).inflate(radius, vertical, radius);
        final List<ContainerTarget> found = new ArrayList<>();
        final int minChunkX = SectionPos.blockToSectionCoord(center.getX() - radius);
        final int maxChunkX = SectionPos.blockToSectionCoord(center.getX() + radius);
        final int minChunkZ = SectionPos.blockToSectionCoord(center.getZ() - radius);
        final int maxChunkZ = SectionPos.blockToSectionCoord(center.getZ() + radius);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) {
                    continue;
                }
                final LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                for (final BlockEntity entity : chunk.getBlockEntities().values()) {
                    final BlockPos pos = entity.getBlockPos();
                    if (box.contains(Vec3.atCenterOf(pos))) {
                        final ContainerTarget target = target(level, entity, true);
                        if (target != null) {
                            found.add(target);
                        }
                    }
                }
            }
        }
        return found;
    }

    /** The container at {@code pos} as it is now, or null when nothing usable stands there. */
    public static @Nullable ContainerTarget targetAt(
            final @NotNull ServerLevel level, final @NotNull BlockPos pos) {
        final BlockEntity entity = level.getBlockEntity(pos);
        return entity == null || entity.isRemoved() ? null : target(level, entity, false);
    }

    private static @Nullable ContainerTarget target(
            final ServerLevel level, final BlockEntity entity, final boolean skipDuplicateHalf) {
        final BlockPos pos = entity.getBlockPos();
        final BlockState state = entity.getBlockState();
        if (state.getBlock() instanceof ChestBlock chest && entity instanceof ChestBlockEntity) {
            if (skipDuplicateHalf
                    && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                    && ChestBlock.getConnectedBlockPos(pos, state).asLong() < pos.asLong()) {
                return null;
            }
            final Container container = ChestBlock.getContainer(chest, state, level, pos, true);
            if (container == null) {
                return null;
            }
            return new ContainerTarget(
                    pos,
                    container,
                    state.is(BlockTags.COPPER_CHESTS)
                            || isNamedInput(entity)
                            || isNamedInput(partner(level, pos, state)));
        }
        if (state.getBlock() instanceof BarrelBlock && entity instanceof Container container) {
            return new ContainerTarget(pos, container, true);
        }
        return null;
    }

    private static @Nullable BlockEntity partner(
            final ServerLevel level, final BlockPos pos, final BlockState state) {
        return state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                ? null
                : level.getBlockEntity(ChestBlock.getConnectedBlockPos(pos, state));
    }

    private static boolean isNamedInput(final @Nullable BlockEntity entity) {
        return entity instanceof Nameable nameable
                && nameable.getCustomName() != null
                && nameable.getCustomName()
                        .getString()
                        .strip()
                        .toLowerCase(Locale.ROOT)
                        .equals(INPUT_NAME);
    }
}
