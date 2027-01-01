package io.github.brainage04.robobuddy.neoforge.client;

import io.github.brainage04.robobuddy.RoboBuddy;
import io.github.brainage04.robobuddy.client.ServerSupport;
import io.github.brainage04.robobuddy.client.renderer.RobotRenderer;
import io.github.brainage04.robobuddy.registry.ModEntities;
import io.github.brainage04.robobuddy.registry.ModParticles;
import net.minecraft.client.particle.HeartParticle;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(value = RoboBuddy.MOD_ID, dist = Dist.CLIENT)
public final class RoboBuddyNeoForgeClient {
    public RoboBuddyNeoForgeClient(final IEventBus modBus) {
        modBus.addListener(
                EntityRenderersEvent.RegisterRenderers.class,
                event -> event.registerEntityRenderer(ModEntities.ROBOT, RobotRenderer::new));
        modBus.addListener(
                EntityRenderersEvent.RegisterLayerDefinitions.class,
                event -> RobotRenderer.registerModelLayers(event::registerLayerDefinition));
        modBus.addListener(
                RegisterParticleProvidersEvent.class,
                event ->
                        event.registerSpriteSet(ModParticles.SLEEP_Z, HeartParticle.Provider::new));
        modBus.addListener(
                BuildCreativeModeTabContentsEvent.class,
                event -> {
                    if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
                        ServerSupport.addCreativeItems(event::accept);
                    }
                });
    }
}
