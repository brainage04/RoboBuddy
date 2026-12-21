package io.github.brainage04.robobuddy.fabric;

import io.github.brainage04.robobuddy.client.RoboBuddyClient;
import io.github.brainage04.robobuddy.client.model.RobotModel;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderer;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.particle.HeartParticle;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class RoboBuddyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ModEntities.ROBOT, RobotRenderer::new);
        ModelLayerRegistry.registerModelLayer(
                RobotRenderer.BODY_LAYER, () -> RobotModel.createLayer(RobotModel.EnumLayer.BODY));
        ModelLayerRegistry.registerModelLayer(
                RobotRenderer.FACE_LAYER, () -> RobotModel.createLayer(RobotModel.EnumLayer.FACE));
        ModelLayerRegistry.registerModelLayer(
                RobotRenderer.HEART_LAYER,
                () -> RobotModel.createLayer(RobotModel.EnumLayer.HEART));
        ModelLayerRegistry.registerModelLayer(
                RobotRenderer.BULB_LAYER, () -> RobotModel.createLayer(RobotModel.EnumLayer.BULB));
        ParticleProviderRegistry.getInstance()
                .register(ModParticles.SLEEP_Z, HeartParticle.Provider::new);
        RoboBuddyClient.initialize();
    }
}
