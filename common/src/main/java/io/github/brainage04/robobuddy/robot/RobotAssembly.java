package io.github.brainage04.robobuddy.robot;

import io.github.brainage04.robobuddy.registry.ModComponents;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModSounds;
import io.github.brainage04.robobuddy.registry.ModStats;
import io.github.brainage04.robobuddy.registry.ModTags;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Copper-Golem-style in-world assembly: a Robot Core on top of a chassis block (iron or copper)
 * turns both blocks into a companion bound to whoever placed the core.
 */
public final class RobotAssembly {
    private static final double SPAWN_Y_OFFSET = 0.05;
    private static final int PARTICLE_BURST = 24;
    private static final double PARTICLE_SPREAD = 0.35;
    private static final double PARTICLE_SPEED = 0.08;
    private static final double SUMMON_TRIGGER_RANGE = 5.0;

    private RobotAssembly() {}

    public static boolean isChassis(final @NotNull BlockState state) {
        return state.is(ModTags.ROBOT_CHASSIS);
    }

    /**
     * Replaces the chassis at {@code chassisPos} and whatever block sits above it with a companion.
     * Returns false and changes nothing when the block at {@code chassisPos} is not a chassis.
     */
    public static boolean assemble(
            final @NotNull Level level,
            final @NotNull BlockPos chassisPos,
            final @NotNull Direction facing,
            final @Nullable LivingEntity placer,
            final @NotNull ItemStack coreStack) {
        if (!(level instanceof ServerLevel serverLevel)
                || !isChassis(level.getBlockState(chassisPos))) {
            return false;
        }
        final RobotEntity robot =
                ModEntities.ROBOT.create(serverLevel, EntitySpawnReason.TRIGGERED);
        if (robot == null) {
            return false;
        }
        level.setBlock(
                chassisPos.above(),
                Blocks.AIR.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        level.setBlock(
                chassisPos,
                Blocks.AIR.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        final Vec3 base = Vec3.atBottomCenterOf(chassisPos);
        robot.snapTo(base.x, base.y + SPAWN_Y_OFFSET, base.z, facing.toYRot(), 0.0F);
        // A tame companion without an owner would sit forever (SitWhenOrderedToGoal), so a
        // companion nobody placed stays wild until someone claims it with an empty hand.
        if (placer instanceof Player player) {
            robot.tame(player);
            player.awardStat(ModStats.ROBOTS_ASSEMBLED);
        }
        final Component name = coreStack.get(DataComponents.CUSTOM_NAME);
        if (name != null) {
            robot.setCustomName(name);
        }
        final DyeColor dye = coreStack.get(ModComponents.ROBOT_DYE);
        if (dye != null) {
            robot.setDye(dye);
        }
        robot.setMode(coreStack.getOrDefault(ModComponents.ROBOT_MODE, EnumRobotMode.FOLLOW));
        serverLevel.addFreshEntity(robot);
        for (final ServerPlayer player :
                serverLevel.getEntitiesOfClass(
                        ServerPlayer.class, robot.getBoundingBox().inflate(SUMMON_TRIGGER_RANGE))) {
            CriteriaTriggers.SUMMONED_ENTITY.trigger(player, robot);
        }
        robot.onAssembled();
        celebrate(serverLevel, robot);
        robot.gameEvent(GameEvent.ENTITY_PLACE);
        serverLevel.updateNeighborsAt(chassisPos, Blocks.AIR);
        serverLevel.updateNeighborsAt(chassisPos.above(), Blocks.AIR);
        return true;
    }

    private static void celebrate(final ServerLevel level, final RobotEntity robot) {
        level.playSound(
                null, robot.blockPosition(), ModSounds.AWAKEN, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.playSound(
                null, robot.blockPosition(), ModSounds.POWER_UP, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.sendParticles(
                ParticleTypes.END_ROD,
                robot.getX(),
                robot.getY() + robot.getBbHeight() / 2,
                robot.getZ(),
                PARTICLE_BURST,
                PARTICLE_SPREAD,
                robot.getBbHeight() / 2,
                PARTICLE_SPREAD,
                PARTICLE_SPEED);
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                robot.getX(),
                robot.getY() + robot.getBbHeight() / 2,
                robot.getZ(),
                PARTICLE_BURST,
                PARTICLE_SPREAD,
                robot.getBbHeight() / 2,
                PARTICLE_SPREAD,
                PARTICLE_SPEED);
    }
}
