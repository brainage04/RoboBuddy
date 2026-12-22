package io.github.brainage04.robobuddy.fabric;

import io.github.brainage04.robobuddy.client.ServerSupport;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderer;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.client.particle.HeartParticle;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.world.item.CreativeModeTabs;

public final class RoboBuddyFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRenderers.register(ModEntities.ROBOT, RobotRenderer::new);
        RobotRenderer.registerModelLayers(
                (location, layer) ->
                        ModelLayerRegistry.registerModelLayer(location, layer::get));
        ParticleProviderRegistry.getInstance()
                .register(ModParticles.SLEEP_Z, HeartParticle.Provider::new);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> ServerSupport.addCreativeItems(output::accept));
    }
}
