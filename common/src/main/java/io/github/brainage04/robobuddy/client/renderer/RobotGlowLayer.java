package io.github.brainage04.robobuddy.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.robobuddy.client.model.RobotModel;
import java.util.function.ToIntFunction;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.NotNull;

/** Draws one emissive part of the companion (face, heart or bulb) from the glow texture. */
public final class RobotGlowLayer extends RenderLayer<RobotRenderState, RobotModel> {
    private static final int MIN_VISIBLE_ALPHA = 3;

    private final RobotModel glowModel;
    private final Identifier texture;
    private final ToIntFunction<RobotRenderState> color;

    public RobotGlowLayer(
            final @NotNull RenderLayerParent<RobotRenderState, RobotModel> parent,
            final @NotNull RobotModel glowModel,
            final @NotNull Identifier texture,
            final @NotNull ToIntFunction<RobotRenderState> color) {
        super(parent);
        this.glowModel = glowModel;
        this.texture = texture;
        this.color = color;
    }

    @Override
    public void submit(
            final @NotNull PoseStack poseStack,
            final @NotNull SubmitNodeCollector collector,
            final int lightCoords,
            final @NotNull RobotRenderState state,
            final float yRot,
            final float xRot) {
        if (state.isInvisible) {
            return;
        }
        final int tint = this.color.applyAsInt(state);
        if (ARGB.alpha(tint) < MIN_VISIBLE_ALPHA) {
            return;
        }
        collector
                .order(1)
                .submitModel(
                        this.glowModel,
                        state,
                        poseStack,
                        RenderTypes.eyes(this.texture),
                        lightCoords,
                        LivingEntityRenderer.getOverlayCoords(state, 0.0F),
                        tint,
                        null,
                        state.outlineColor);
    }
}
