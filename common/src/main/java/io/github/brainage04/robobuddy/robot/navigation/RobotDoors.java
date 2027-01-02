package io.github.brainage04.robobuddy.robot.navigation;

import it.unimi.dsi.fastutil.objects.Object2BooleanLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;

/**
 * Uses doors, fence gates and trapdoors for a robot and puts them back once it is through. Only
 * what the robot itself changed is put back, and never while anybody stands in it.
 */
final class RobotDoors {
    /** Farther away than this, the robot went another way. */
    private static final double GONE_DISTANCE_SQR = 9.0;

    /** Another robot this close to the opening and on its way is about to go through. */
    private static final double QUEUE_DISTANCE = 1.5;

    private static final double ABOVE_FLOOR = 0.01;

    private final Mob robot;
    private final Level level;

    /** Openings the robot changed, each with whether it has been inside since. */
    private final Object2BooleanLinkedOpenHashMap<BlockPos> changed =
            new Object2BooleanLinkedOpenHashMap<>();

    /** The same openings, each with the state the robot gave it. */
    private final Object2BooleanLinkedOpenHashMap<BlockPos> opened =
            new Object2BooleanLinkedOpenHashMap<>();

    RobotDoors(final Mob robot, final Level level) {
        this.robot = robot;
        this.level = level;
    }

    /** False if there is nothing to open or close here. */
    boolean use(final BlockPos pos, final boolean open) {
        final BlockState state = this.level.getBlockState(pos);
        if (!state.hasProperty(BlockStateProperties.OPEN)) {
            return false;
        }
        if (state.getValue(BlockStateProperties.OPEN) != open) {
            this.set(pos, state, open);
            // Changed twice is back to how somebody else left it.
            if (this.changed.containsKey(pos)) {
                this.changed.removeBoolean(pos);
                this.opened.removeBoolean(pos);
            } else {
                this.changed.put(pos.immutable(), false);
                this.opened.put(pos.immutable(), open);
            }
        }
        return true;
    }

    void tick(final boolean underway) {
        if (this.changed.isEmpty()) {
            return;
        }
        final var entries = this.changed.object2BooleanEntrySet().fastIterator();
        while (entries.hasNext()) {
            final var entry = entries.next();
            final BlockPos pos = entry.getKey();
            if (!this.level.isLoaded(pos)) {
                continue;
            }
            final BlockState state = this.level.getBlockState(pos);
            if (!this.isOurs(pos, state)) {
                this.opened.removeBoolean(pos);
                entries.remove();
                continue;
            }
            final AABB opening = opening(pos, state);
            if (this.robot.getBoundingBox().intersects(opening)) {
                // Brushing it while lining up does not count as having been through.
                if (opening.contains(this.robot.position().add(0.0, ABOVE_FLOOR, 0.0))) {
                    entry.setValue(true);
                }
                continue;
            }
            final boolean through =
                    entry.getBooleanValue()
                            || !underway
                            || this.robot.position().distanceToSqr(opening.getCenter())
                                    > GONE_DISTANCE_SQR;
            if (through && !this.isBusy(opening)) {
                this.set(pos, state, !this.opened.removeBoolean(pos));
                entries.remove();
            }
        }
    }

    void restoreAll() {
        for (final BlockPos pos : this.changed.keySet()) {
            if (this.level.isLoaded(pos)) {
                final BlockState state = this.level.getBlockState(pos);
                if (this.isOurs(pos, state)) {
                    this.set(pos, state, !this.opened.getBoolean(pos));
                }
            }
        }
        this.changed.clear();
        this.opened.clear();
    }

    /** Still as the robot left it, and not held that way by redstone. */
    private boolean isOurs(final BlockPos pos, final BlockState state) {
        return state.hasProperty(BlockStateProperties.OPEN)
                && state.getValue(BlockStateProperties.OPEN) == this.opened.getBoolean(pos)
                && !state.getValueOrElse(BlockStateProperties.POWERED, false);
    }

    /** The block itself and, for what one stands on or that is two high, the block above. */
    private static AABB opening(final BlockPos pos, final BlockState state) {
        final AABB block = new AABB(pos);
        return state.getBlock() instanceof FenceGateBlock ? block : block.expandTowards(0, 1, 0);
    }

    private boolean isBusy(final AABB opening) {
        if (!this.level.getEntitiesOfClass(LivingEntity.class, opening).isEmpty()) {
            return true;
        }
        return !this.level
                .getEntitiesOfClass(
                        Mob.class,
                        opening.inflate(QUEUE_DISTANCE, 0, QUEUE_DISTANCE),
                        mob ->
                                mob != this.robot
                                        && mob.getNavigation()
                                                instanceof final RobotNavigation other
                                        && other.isUnderway())
                .isEmpty();
    }

    private void set(final BlockPos pos, final BlockState state, final boolean open) {
        if (state.getBlock() instanceof final DoorBlock door) {
            door.setOpen(this.robot, this.level, state, pos, open);
            return;
        }
        this.level.setBlock(
                pos,
                state.setValue(BlockStateProperties.OPEN, open),
                Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        final boolean gate = state.getBlock() instanceof FenceGateBlock;
        final SoundEvent sound =
                gate
                        ? open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE
                        : open
                                ? SoundEvents.WOODEN_TRAPDOOR_OPEN
                                : SoundEvents.WOODEN_TRAPDOOR_CLOSE;
        this.level.playSound(this.robot, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        this.level.gameEvent(this.robot, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }
}
