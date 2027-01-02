package io.github.brainage04.pathfinding;

import static io.github.brainage04.pathfinding.BlockCodes.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 26.3 block states as BlockCodes, by state ID. Anything whose shape or effect on movement is not
 * modeled becomes UNKNOWN, which the planner treats as a wall that cannot be stood on.
 */
public final class VanillaBlocks {
    private static final Direction[] SIDES = {
        Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    /** Codes that stand for a shape alone, most permissive first. */
    private static final int[] PLAIN = plainCodes();

    private final byte[] codes;

    /** mineable selects full cubes that the actor may break; placed blocks must be among them. */
    public VanillaBlocks(Predicate<BlockState> mineable) {
        codes = new byte[Block.BLOCK_STATE_REGISTRY.size()];
        var known = new java.util.IdentityHashMap<VoxelShape, Integer>();
        for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
            int code = encode(state, known);
            if (code == FIXED && mineable.test(state)) code = CUBE;
            codes[Block.getId(state)] = (byte) code;
        }
    }

    public byte code(BlockState state) {
        return codes[Block.getId(state)];
    }

    private static int[] plainCodes() {
        List<Integer> codes = new ArrayList<>(List.of(AIR, FIXED));
        for (int code = BOTTOM_STAIR; code < WATER; code++) codes.add(code);
        for (int i = 0; i < 4; i++) codes.add(PLATE + i);
        for (int i = 0; i < 16; i++) codes.add(FENCE + i);
        for (int i = 0; i < 16; i++) codes.add(CORNER + i);
        return codes.stream().mapToInt(i -> i).toArray();
    }

    static VoxelShape shape(int code) {
        VoxelShape shape = Shapes.empty();
        for (Box b : SHAPES[code])
            shape = Shapes.or(shape, Shapes.box(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1()));
        return shape;
    }

    private static int side(Direction facing) {
        return Arrays.asList(SIDES).indexOf(facing);
    }

    private static int encode(BlockState state, java.util.Map<VoxelShape, Integer> known) {
        Block block = state.getBlock();
        var fluid = state.getFluidState();
        if (!fluid.isEmpty()) {
            boolean open =
                    state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
            if (!open || block == Blocks.BUBBLE_COLUMN) return UNKNOWN;
            if (fluid.is(FluidTags.LAVA)) return fluid.isSource() ? LAVA : LAVA_FLOW;
            if (!fluid.is(FluidTags.WATER)) return UNKNOWN;
            return fluid.isSource()
                    ? WATER
                    : fluid.getAmount() == 8 ? WATER_FALL : WATER_FLOW + fluid.getAmount();
        }
        if (state.isAir()) return AIR;
        if (block == Blocks.SOUL_SAND) return SOUL_SAND;
        if (block == Blocks.HONEY_BLOCK) return HONEY;
        if (block == Blocks.POWDER_SNOW) return POWDER_SNOW;
        if (block == Blocks.MAGMA_BLOCK) return MAGMA;
        if (block instanceof BaseFireBlock) return FIRE;
        if (block == Blocks.BLUE_ICE) return BLUE_ICE;
        if (block == Blocks.ICE || block == Blocks.PACKED_ICE || block == Blocks.FROSTED_ICE)
            return ICE;
        // Blocks that act on whoever is inside or on top of them need their own code.
        if (block.hasDynamicShape()
                || acts(block)
                || block.getFriction() != 0.6F
                || block.getSpeedFactor() != 1
                || block.getJumpFactor() != 1) return UNKNOWN;
        int open =
                state.hasProperty(BlockStateProperties.OPEN)
                                && state.getValue(BlockStateProperties.OPEN)
                        ? 1
                        : 0;
        if (block instanceof LadderBlock) return LADDER + side(state.getValue(LadderBlock.FACING));
        if (block instanceof FenceGateBlock) {
            return GATE + (side(state.getValue(FenceGateBlock.FACING)) & 1) * 2 + open;
        }
        if (block instanceof DoorBlock door && door.type().canOpenByHand()) {
            boolean right = state.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT;
            return DOOR + 4 * side(state.getValue(DoorBlock.FACING)) + (right ? 2 : 0) + open;
        }
        if (block instanceof TrapDoorBlock) {
            int facing = side(state.getValue(TrapDoorBlock.FACING));
            boolean top = state.getValue(TrapDoorBlock.HALF) == Half.TOP;
            if (block != Blocks.IRON_TRAPDOOR) return HATCH + 4 * facing + (top ? 2 : 0) + open;
            return open != 0 ? TRAPDOOR + facing : top ? HIGH_HATCH : LOW_HATCH;
        }
        return known.computeIfAbsent(
                state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO),
                shape -> {
                    for (int code : PLAIN) {
                        if (!Shapes.joinIsNotEmpty(shape, shape(code), BooleanOp.NOT_SAME))
                            return code;
                    }
                    return UNKNOWN;
                });
    }

    private static boolean acts(Block block) {
        return overrides(block, "entityInside")
                || overrides(block, "stepOn")
                || overrides(block, "fallOn")
                || overrides(block, "getEntityInsideCollisionShape");
    }

    private static boolean overrides(Block block, String method) {
        for (Class<?> c = block.getClass();
                c != Block.class && c != BlockBehaviour.class;
                c = c.getSuperclass()) {
            for (var m : c.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        }
        return false;
    }
}
