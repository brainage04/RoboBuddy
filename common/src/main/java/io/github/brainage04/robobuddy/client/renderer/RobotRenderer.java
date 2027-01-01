package io.github.brainage04.robobuddy.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.client.model.RobotModel;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AnimationState;
import org.jetbrains.annotations.NotNull;

public final class RobotRenderer extends MobRenderer<RobotEntity, RobotRenderState, RobotModel> {
    private static final Identifier TEXTURE = RoboBuddy.id("textures/entity/robot.png");
    private static final Identifier GLOW_TEXTURE = RoboBuddy.id("textures/entity/robot_glow.png");
    private static final float SHADOW_RADIUS = 0.35F;
    private static final float MILLIS_PER_SECOND = 1000.0F;
    private static final EnumRobotAction[] ACTIONS = EnumRobotAction.values();

    public RobotRenderer(final @NotNull EntityRendererProvider.Context context) {
        super(context, bake(context, RobotModel.EnumLayer.BODY), SHADOW_RADIUS);
        this.addGlow(context, RobotModel.EnumLayer.FACE, RobotGlow::faceColor);
        this.addGlow(context, RobotModel.EnumLayer.HEART, RobotGlow::heartColor);
        this.addGlow(context, RobotModel.EnumLayer.HEART_SHINE, RobotGlow::heartShineColor);
        this.addGlow(context, RobotModel.EnumLayer.BULB, RobotGlow::bulbColor);
        this.addLayer(new ItemInHandLayer<>(this));
    }

    /** Passes every model layer to the loader's registry. */
    public static void registerModelLayers(
            final @NotNull BiConsumer<ModelLayerLocation, Supplier<LayerDefinition>> registry) {
        for (final RobotModel.EnumLayer layer : RobotModel.EnumLayer.values()) {
            registry.accept(location(layer), () -> RobotModel.createLayer(layer));
        }
    }

    private static ModelLayerLocation location(final RobotModel.EnumLayer layer) {
        return new ModelLayerLocation(RoboBuddy.id("robot"), layer.name().toLowerCase(Locale.ROOT));
    }

    private static RobotModel bake(
            final EntityRendererProvider.Context context, final RobotModel.EnumLayer layer) {
        return new RobotModel(context.bakeLayer(location(layer)), layer);
    }

    private void addGlow(
            final EntityRendererProvider.Context context,
            final RobotModel.EnumLayer layer,
            final ToIntFunction<RobotRenderState> color) {
        this.addLayer(new RobotGlowLayer(this, bake(context, layer), GLOW_TEXTURE, color));
    }

    @Override
    public @NotNull Identifier getTextureLocation(final @NotNull RobotRenderState state) {
        return TEXTURE;
    }

    @Override
    public @NotNull RobotRenderState createRenderState() {
        return new RobotRenderState();
    }

    @Override
    protected void scale(
            final @NotNull RobotRenderState state, final @NotNull PoseStack poseStack) {
        poseStack.scale(RobotModel.MODEL_SCALE, RobotModel.MODEL_SCALE, RobotModel.MODEL_SCALE);
    }

    @Override
    public void extractRenderState(
            final @NotNull RobotEntity entity,
            final @NotNull RobotRenderState state,
            final float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        ArmedEntityRenderState.extractArmedEntityRenderState(
                entity, state, this.itemModelResolver, partialTicks);
        state.emotion = entity.getEmotion();
        state.sleeping = entity.isRobotSleeping();
        state.sitting = (entity.isInSittingPose() || entity.isPassenger()) && !state.sleeping;
        state.carrying = !entity.getMainHandItem().isEmpty();
        state.lowHealth = entity.isLowHealth();
        state.healthFraction = entity.getHealth() / entity.getMaxHealth();
        state.hurt = entity.hurtDuration > 0 ? (float) entity.hurtTime / entity.hurtDuration : 0.0F;
        state.idlePhase = entity.getId();
        state.dye = entity.getDye();
        entity.poseBlend()
                .update(
                        state.ageInTicks,
                        state.emotion,
                        state.sitting,
                        state.sleeping,
                        state.carrying,
                        state.hurt);
        state.applyBlend(entity.poseBlend());
        for (final EnumRobotAction action : ACTIONS) {
            final AnimationState animation = entity.animation(action);
            state.actionSeconds[action.ordinal()] =
                    animation.isStarted()
                            ? animation.getTimeInMillis(state.ageInTicks) / MILLIS_PER_SECOND
                            : RobotRenderState.NOT_RUNNING;
        }
    }
}
