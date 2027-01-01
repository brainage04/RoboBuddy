package io.github.brainage04.robobuddy.advancement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.brainage04.robobuddy.registry.ModTriggers;
import io.github.brainage04.robobuddy.robot.EnumRobotMilestone;
import java.util.Optional;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.NotNull;

/** Fires for the owner when their companion reaches a milestone for the first time in a world. */
public final class RobotMilestoneTrigger
        extends SimpleCriterionTrigger<RobotMilestoneTrigger.TriggerInstance> {
    @Override
    public @NotNull Codec<TriggerInstance> codec() {
        return TriggerInstance.CODEC;
    }

    public void trigger(
            final @NotNull ServerPlayer player, final @NotNull EnumRobotMilestone milestone) {
        this.trigger(player, instance -> instance.milestone() == milestone);
    }

    public record TriggerInstance(
            Optional<Holder<LootItemCondition>> player, EnumRobotMilestone milestone)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<TriggerInstance> CODEC =
                RecordCodecBuilder.create(
                        instance ->
                                instance.group(
                                                LootItemCondition.CODEC
                                                        .optionalFieldOf("player")
                                                        .forGetter(TriggerInstance::player),
                                                EnumRobotMilestone.CODEC
                                                        .fieldOf("milestone")
                                                        .forGetter(TriggerInstance::milestone))
                                        .apply(instance, TriggerInstance::new));

        public static @NotNull Criterion<TriggerInstance> of(
                final @NotNull EnumRobotMilestone milestone) {
            return ModTriggers.MILESTONE.createCriterion(
                    new TriggerInstance(Optional.empty(), milestone));
        }
    }
}
