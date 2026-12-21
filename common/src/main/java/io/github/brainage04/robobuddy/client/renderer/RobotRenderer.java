package io.github.brainage04.robobuddy.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.client.model.RobotModel;
import io.github.brainage04.robobuddy.robot.EnumRobotAction;
import io.github.brainage04.robobuddy.robot.RobotEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

public final class RobotRenderer extends MobRenderer<RobotEntity, RobotRenderState, RobotModel> {
    public static final ModelLayerLocation BODY_LAYER = layer("body");
    public static final ModelLayerLocation FACE_LAYER = layer("face");
    public static final ModelLayerLocation HEART_LAYER = layer("heart");
    public static final ModelLayerLocation BULB_LAYER = layer("bulb");

    private static final Identifier TEXTURE = RoboBuddy.id("textures/entity/robot.png");
    private static final Identifier GLOW_TEXTURE = RoboBuddy.id("textures/entity/robot_glow.png");
    private static final float SHADOW_RADIUS = 0.35F;
    private static final float MILLIS_PER_SECOND = 1000.0F;

    public RobotRenderer(final @NotNull EntityRendererProvider.Context context) {
        super(
                context,
                new RobotModel(context.bakeLayer(BODY_LAYER), RobotModel.EnumLayer.BODY),
                SHADOW_RADIUS);
        this.addLayer(
                new RobotGlowLayer(
                        this,
                        new RobotModel(context.bakeLayer(FACE_LAYER), RobotModel.EnumLayer.FACE),
                        GLOW_TEXTURE,
                        RobotGlow::faceColor));
        this.addLayer(
                new RobotGlowLayer(
                        this,
                        new RobotModel(context.bakeLayer(HEART_LAYER), RobotModel.EnumLayer.HEART),
                        GLOW_TEXTURE,
                        RobotGlow::heartColor));
        this.addLayer(
                new RobotGlowLayer(
                        this,
                        new RobotModel(context.bakeLayer(BULB_LAYER), RobotModel.EnumLayer.BULB),
                        GLOW_TEXTURE,
                        RobotGlow::bulbColor));
        this.addLayer(new ItemInHandLayer<>(this));
    }

    private static ModelLayerLocation layer(final String name) {
        return new ModelLayerLocation(RoboBuddy.id("robot"), name);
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
        for (final EnumRobotAction action : EnumRobotAction.values()) {
            state.actionSeconds[action.ordinal()] =
                    entity.animation(action).isStarted()
                            ? entity.animation(action).getTimeInMillis(state.ageInTicks)
                                    / MILLIS_PER_SECOND
                            : RobotRenderState.NOT_RUNNING;
        }
    }
}
