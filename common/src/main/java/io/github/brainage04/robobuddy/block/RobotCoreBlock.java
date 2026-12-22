package io.github.brainage04.robobuddy.block;

import io.github.brainage04.robobuddy.robot.RobotAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The brain of a companion. Placed on a chassis block it assembles the companion. */
public final class RobotCoreBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 10.0, 13.0);

    public RobotCoreBlock(final @NotNull BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(
                this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(
            final @NotNull StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(final @NotNull BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected @NotNull VoxelShape getShape(
            final @NotNull BlockState state,
            final @NotNull BlockGetter level,
            final @NotNull BlockPos pos,
            final @NotNull CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void setPlacedBy(
            final @NotNull Level level,
            final @NotNull BlockPos pos,
            final @NotNull BlockState state,
            final @Nullable LivingEntity placer,
            final @NotNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        RobotAssembly.assemble(level, pos.below(), state.getValue(FACING), placer, stack);
    }
}
