package io.github.brainage04.robobuddy.robot.work;

import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

/** Harvests a fully grown crop and replants it at age 0 for one seed. */
public final class HarvestTask extends WorkTask {
    private static final int HORIZONTAL_RADIUS = 10;
    private static final int VERTICAL_RADIUS = 2;
    private static final int REPATH_TICKS = 10;
    private static final int MAX_TICKS = 300;
    private static final int SWING_DELAY_TICKS = 6;

    private @Nullable BlockPos target;
    private int ticks;
    private int swingTicks;

    public HarvestTask(final WorkContext context) {
        super(context);
    }

    @Override
    public boolean start() {
        final BlockPos center = this.context.center();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        center.offset(-HORIZONTAL_RADIUS, -VERTICAL_RADIUS, -HORIZONTAL_RADIUS),
                        center.offset(HORIZONTAL_RADIUS, VERTICAL_RADIUS, HORIZONTAL_RADIUS))) {
            if (this.isMature(pos) && !this.context.isBlocked(pos)) {
                final double distance = pos.distToCenterSqr(this.context.robot.position());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = pos.immutable();
                }
            }
        }
        this.target = best;
        this.ticks = 0;
        this.swingTicks = 0;
        if (best == null) {
            return false;
        }
        if (!this.context.moveNear(best) && !this.context.isNear(best)) {
            this.context.block(best);
            this.target = null;
            return false;
        }
        return true;
    }

    private boolean isMature(final BlockPos pos) {
        final BlockState state = this.context.level.getBlockState(pos);
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    @Override
    public boolean tick() {
        final BlockPos pos = this.target;
        if (pos == null || !this.isMature(pos)) {
            return true;
        }
        if (++this.ticks > MAX_TICKS) {
            this.context.block(pos);
            return true;
        }
        if (!this.context.isNear(pos)) {
            if (this.ticks % REPATH_TICKS == 0 && !this.context.moveNear(pos)) {
                this.context.block(pos);
                return true;
            }
            return false;
        }
        this.context.robot.getNavigation().stop();
        if (this.swingTicks == 0) {
            this.context.robot.triggerAction(EnumRobotAction.HARVEST);
        }
        if (++this.swingTicks < SWING_DELAY_TICKS) {
            return false;
        }
        this.harvest(pos);
        return true;
    }

    private void harvest(final BlockPos pos) {
        final BlockState state = this.context.level.getBlockState(pos);
        final CropBlock crop = (CropBlock) state.getBlock();
        final RobotEntity robot = this.context.robot;
        final List<ItemStack> drops =
                Block.getDrops(state, this.context.level, pos, null, robot, ItemStack.EMPTY);
        this.context.level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        this.context.level.gameEvent(robot, GameEvent.BLOCK_DESTROY, pos);
        robot.recordAction(ModStats.CROPS_HARVESTED, 1, null);
        this.context.countHarvest();
        final boolean replanted =
                takeSeed(
                        drops,
                        robot.getInventory(),
                        state.getCloneItemStack(this.context.level, pos, false));
        this.context.level.setBlock(
                pos,
                replanted ? crop.getStateForAge(0) : Blocks.AIR.defaultBlockState(),
                Block.UPDATE_ALL);
        for (final ItemStack drop : drops) {
            final ItemStack rest = robot.getInventory().addItem(drop);
            if (!rest.isEmpty()) {
                final ItemEntity entity =
                        new ItemEntity(
                                this.context.level,
                                pos.getX() + 0.5,
                                pos.getY() + 0.5,
                                pos.getZ() + 0.5,
                                rest);
                this.context.level.addFreshEntity(entity);
            }
        }
    }

    /**
     * Pays for a replant with one {@code seed} from {@code drops}, or else from {@code pouch}.
     * Returns false and changes nothing when neither holds one.
     */
    public static boolean takeSeed(
            final List<ItemStack> drops, final Container pouch, final ItemStack seed) {
        for (final ItemStack drop : drops) {
            if (!drop.isEmpty() && ItemStack.isSameItemSameComponents(drop, seed)) {
                drop.shrink(1);
                return true;
            }
        }
        for (int slot = 0; slot < pouch.getContainerSize(); slot++) {
            final ItemStack held = pouch.getItem(slot);
            if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, seed)) {
                held.shrink(1);
                return true;
            }
        }
        return false;
    }
}
