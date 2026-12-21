package io.github.brainage04.robobuddy.item;

import io.github.brainage04.robobuddy.robot.RobotAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

/**
 * Placing the core on top of a chassis assembles a companion. Using it on any face of a chassis
 * does the same without placing the block. A core never becomes a block anywhere else, so its name
 * and mode are never lost.
 */
public final class RobotCoreItem extends BlockItem {
    public static final String ASSEMBLY_HINT_KEY = "robobuddy.message.assembly_hint";

    public RobotCoreItem(
            final @NotNull Block block,
            final @NotNull net.minecraft.world.item.Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public @NotNull InteractionResult useOn(final @NotNull UseOnContext context) {
        final Level level = context.getLevel();
        final BlockPos chassisPos = context.getClickedPos();
        if (!RobotAssembly.isChassis(level.getBlockState(chassisPos))
                || !level.getBlockState(chassisPos.above()).canBeReplaced()) {
            final BlockPos placePos = new BlockPlaceContext(context).getClickedPos();
            if (!RobotAssembly.isChassis(level.getBlockState(placePos.below()))) {
                if (!level.isClientSide() && context.getPlayer() != null) {
                    context.getPlayer()
                            .sendOverlayMessage(Component.translatable(ASSEMBLY_HINT_KEY));
                }
                return InteractionResult.FAIL;
            }
            return super.useOn(context);
        }
        final var player = context.getPlayer();
        if (player != null
                && (!player.mayBuild()
                        || !level.mayInteract(player, chassisPos)
                        || !level.mayInteract(player, chassisPos.above()))) {
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (RobotAssembly.assemble(
                level,
                chassisPos,
                context.getHorizontalDirection().getOpposite(),
                context.getPlayer(),
                context.getItemInHand())) {
            context.getItemInHand().consume(1, context.getPlayer());
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }
}
